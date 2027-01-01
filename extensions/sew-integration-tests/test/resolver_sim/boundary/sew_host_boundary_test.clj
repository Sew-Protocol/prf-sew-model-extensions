(ns resolver-sim.boundary.sew-host-boundary-test
  "Configuration 2 (PRF with Sew) of the application boundary contract
   (PRF docs/architecture/application-boundary.md): with Sew on the classpath
   and Sew's explicit host options supplied, Sew's protocol, suites and
   scenarios are discovered and execute. Configurations 1 and 3 (PRF alone;
   unavailable application) are PRF's `boundary.application-boundary-test`;
   the last test here checks Sew's own host map against that contract."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [resolver-sim.benchmark.cli :as benchmark-cli]
            [resolver-sim.cli.dispatch :as dispatch]
            [resolver-sim.commands.scenario-extraction :as extraction]
            [resolver-sim.contract-model.replay :as replay]
            [resolver-sim.io.resource-path :as rp]
            [resolver-sim.io.scenarios :as sc]
            [resolver-sim.protocols.protocol :as proto]
            [resolver-sim.protocols.registry :as preg]
            [resolver-sim.protocols.sew :as sew]
            [resolver-sim.protocols.sew.host :as host]
            [resolver-sim.protocols.sew.suites :as sew-suites]
            [resolver-sim.scenario.suites :as suites]))

(def ^:private scenario-resource "scenarios/edn/S65_spe-fork-event-id-inheritance.edn")

(deftest sew-protocol-is-discovered-when-sew-is-on-the-classpath
  (is (some? (preg/get-protocol "sew-v1")))
  (is (some #{"sew-v1"} (preg/known-protocol-ids)))
  (is (some #{"yield-v1"} (preg/known-protocol-ids)) "generic protocols stay available"))

(deftest sew-suites-resolve-from-sews-explicit-registry
  (let [registry (sew-suites/registry)]
    (is (= "sew-v1" (suites/suite-protocol-id registry :suite/prf-replay-v1)))
    (is (pos? (count (suites/suite-paths registry :suite/prf-replay-v1))))
    (is (some #{:suite/yield-partial-fill-v1} (keys registry)) "composed with the generic registry")
    (testing "the generic registry alone does not carry the Sew suite"
      (is (not-any? #{:suite/prf-replay-v1} (keys (suites/compose-suite-registry {})))))))

(deftest sew-v1-scenario-executes-and-host-options-supply-classification
  (let [scenario (sc/load-scenario-file scenario-resource)
        result (replay/replay-with-protocol sew/protocol scenario)]
    (is (= :pass (:outcome result)))
    (testing "the sew-v1 bridges resolve once Sew has registered the adapter"
      (is (some? (replay/sew-check-invariants-single (:world result)))))
    (testing "host options supply the claimable classification Sew owns"
      (let [replay-result {:protocol/id "sew-v1" :outcome (:outcome result) :world (:world result)
                           :source {:scenario-id (:scenario-id scenario)}}
            doc (extraction/claimable-classification
                 replay-result "run-boundary" (:claimable-classification-fns host/host-opts))]
        (is (= "claimable-classification.v2" (get doc :schema_version (get doc "schema_version"))))))))

(deftest sews-host-options-satisfy-the-contract-prf-validates
  ;; PRF rejects a missing or non-function entry with an ex-info naming
  ;; :claimable-classification-fns (PRF boundary test, configuration 3). Sew's
  ;; own map must therefore carry a function for its protocol id, and the
  ;; missing-option leg is reproducible against the Sew replay.
  (is (fn? (get-in host/host-opts [:claimable-classification-fns "sew-v1"])))
  (let [replay-result {:protocol/id "sew-v1" :outcome :pass :world {} :source {:scenario-id "x"}}
        data (try (extraction/claimable-classification replay-result "run-boundary" {"other" identity})
                  nil
                  (catch clojure.lang.ExceptionInfo e (ex-data e)))]
    (is (= :claimable-classification-fns (:missing-option data))
        "a host map that lacks sew-v1 is rejected with a named option, even with Sew on the classpath")))

;; --- Host-declared application capability -----------------------------------

(defn- captured-run
  "Run `f` with stdout captured; returns {:exit ... :out \"...\"}."
  [f]
  (let [out (java.io.StringWriter.)
        exit (binding [*out* out] (f))]
    {:exit exit :out (str out)}))

(deftest sew-gated-command-is-accepted-through-the-sew-host-and-rejected-bare
  (let [args ["benchmark" "validate"]
        bare (captured-run #(dispatch/run args))
        hosted (captured-run #(host/run-cli args))]
    (testing "bare dispatch with no host options rejects a sew-v1 command"
      (is (= 2 (:exit bare)))
      (is (str/includes? (:out bare) "requires the application capability \"sew-v1\""))
      (is (str/includes? (:out bare) "which the host has not declared")))
    (testing "the Sew host declares sew-v1 and the command is accepted"
      (is (not (str/includes? (:out hosted) "requires the application capability")))
      (is (not (str/includes? (:out hosted) "Command unavailable"))))
    (testing "the host declaration is the Sew capability, not an ambient default"
      (is (= #{"sew-v1"} (:capabilities host/host-opts))))))

;; --- Host-declared suite registry ----------------------------------------------

(deftest host-opts-carry-sew-suite-registry-that-resolves-force-authorisation
  ;; run-benchmark reads the host's :suite-registry to resolve a Sew pack's
  ;; suite references; without it the registered benchmark id cannot run.
  (let [registry (:suite-registry host/host-opts)
        suite-key :suite/force-authorisation-custody-v1]
    (is (map? registry) "the Sew host declares an explicit suite registry")
    (is (= "sew-v1" (suites/suite-protocol-id registry suite-key)))
    (is (= 2 (count (suites/suite-paths registry suite-key)))
        "the force-authorisation suite names its two scenarios")
    (is (= registry (sew-suites/registry))
        "the host carries Sew's registry, not an ambient or global one")))

;; --- Scenarios without a :protocol key ----------------------------------------

(def ^:private protocol-less-scenario
  "S-DR-084 carries no :protocol key; it is a Sew scenario by its resource home."
  "scenarios/edn/S-DR-084-evidence-after-settlement-rejected.edn")

(defn- temp-run-root []
  (str (java.nio.file.Files/createTempDirectory
        "sew-host-s-dr-084-"
        (into-array java.nio.file.attribute.FileAttribute []))))

(deftest protocol-less-sew-scenario-executes-through-the-sew-host
  ;; The host defaults the protocol, so the :execute phase replays the scenario.
  ;; Later phases (artifact extraction) are outside this test's scope; the
  ;; assertion is that the replay itself no longer fails on a nil protocol.
  (let [scenario-path (or (some-> (io/resource protocol-less-scenario) .getPath)
                          protocol-less-scenario)
        _ (is (nil? (:protocol (sc/load-scenario-file scenario-path)))
              "the fixture really lacks a :protocol key")
        result (host/run-scenario-main [scenario-path "--run-root" (temp-run-root)])
        execute (first (filter #(= :execute (:phase %)) (:phases result)))]
    (testing "the :execute phase replays the scenario to completion"
      (is (= :completed (:status execute))
          (pr-str (select-keys result [:error :command/status :phases]))))
    (testing "the failure that motivated the host default is gone"
      (is (not (str/includes? (str (:error result)) "String.hashCode()"))))
    (testing "the default is scoped to the host call"
      (is (nil? preg/default-protocol-id)))))

(deftest public-world-projection-accepts-prf-keyword-query
  (let [scenario (sc/load-scenario-file scenario-resource)
        result (replay/replay-with-protocol sew/protocol scenario)
        projection (proto/project-state sew/protocol (:world result) :public-world)]
    (is (map? projection))
    (is (contains? projection :escrow-count))
    (is (not (contains? projection :params)))))

;; --- Sew benchmark pack ids through the host's benchmark index ---------------

(def ^:private sew-benchmark-id "sew/force-authorisation-custody-v1")
(def ^:private prf-default-benchmark-id "prf-core/prf-yield-partial-fill-v1")

(deftest sew-benchmark-ids-resolve-only-through-the-sew-host-binding
  (testing "inside the host binding, a Sew pack id and a PRF default id both resolve"
    (let [sew-manifest (host/with-benchmark-index
                         #(benchmark-cli/resolve-benchmark-manifest sew-benchmark-id))
          prf-manifest (host/with-benchmark-index
                         #(benchmark-cli/resolve-benchmark-manifest prf-default-benchmark-id))]
      (is (str/ends-with? sew-manifest "force-authorisation-custody-v1.edn"))
      (is (some? (rp/resolve-path sew-manifest)) "the Sew manifest is on the classpath")
      (is (str/starts-with? prf-manifest "resource:") "PRF default index still resolves")))
  (testing "without the host binding the Sew id does not resolve; the PRF default id does"
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Unknown benchmark ID"
                          (benchmark-cli/resolve-benchmark-manifest sew-benchmark-id)))
    (is (some? (benchmark-cli/resolve-benchmark-manifest prf-default-benchmark-id)))))
