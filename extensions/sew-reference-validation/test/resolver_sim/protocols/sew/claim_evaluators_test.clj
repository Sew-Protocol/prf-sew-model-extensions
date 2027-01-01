(ns resolver-sim.protocols.sew.claim-evaluators-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [resolver-sim.benchmark.claims :as claims]
            [resolver-sim.benchmark.coverage :as coverage]
            [resolver-sim.protocols.sew.claim-evaluators :as sew-claims]))

(defn- reversal-result
  [scenario-id invariant-overrides]
  {:scenario/id scenario-id
   :outcome :pass
   :checks {:expectations {:ok? true}}
   :invariant-results (mapv (fn [id]
                              {:id id
                               :result (get invariant-overrides id :pass)})
                            [:slash-distribution-consistent
                             :resolver/balances-conserved
                             :conservation-of-funds])})

(defn- appeal-result
  [scenario-id verdict]
  {:scenario-id scenario-id
   :checks {:theory {:result {:equilibrium-results
                              {:appeal-decision-rationality {:status verdict}}}}}})

(deftest evaluators-cover-exactly-the-application-evaluated-claims
  (is (= claims/application-evaluated-claims (set (keys (sew-claims/evaluators)))))
  (is (= (set (keys sew-claims/reversal-claim-coverage))
         (disj claims/application-evaluated-claims :claim/appeal-decision-rationality))))

(deftest reversal-claims-verify-declared-coverage-and-conservation
  (let [evaluators (sew-claims/evaluators)
        scenario-ids ["DR-N-001-reversal-slash-appeal-lifecycle"
                      "DR-N-002-reversal-slash-appeal-rejected"
                      "DR-N-003-reversal-slash-appeal-window-expired"
                      "DR-N-004-reversal-slash-appeal-wrong-party"]
        results (mapv #(reversal-result % {}) scenario-ids)
        pass-result (claims/evaluate-claim
                     :claim/reversal-reviewer-due-process
                     {:benchmark/results results}
                     :low evaluators)
        conservation-failure (claims/evaluate-claim
                              :claim/reversal-reviewer-due-process
                              {:benchmark/results
                               (assoc results 0
                                      (reversal-result (first scenario-ids)
                                                       {:conservation-of-funds :fail}))}
                              :low evaluators)
        missing-scenario (claims/evaluate-claim
                          :claim/reversal-reviewer-due-process
                          {:benchmark/results (vec (rest results))}
                          :low evaluators)]
    (testing "a claim passes only when every registered scenario supplies the required checks"
      (is (= :pass (:claim/outcome pass-result)))
      (is (= 4 (count (:claim/assertions pass-result))))
      (is (every? :holds? (:claim/assertions pass-result))))
    (testing "conservation of funds is an explicit required invariant"
      (is (= :fail (:claim/outcome conservation-failure)))
      (is (= [:reversal-claim-scenario-failed]
             (:claim/evidence conservation-failure)))
      (is (= [:conservation-of-funds]
             (get-in conservation-failure [:claim/assertions 0 :invariants/failed]))))
    (testing "negative control: a registered scenario that did not run fails the claim"
      (is (= :fail (:claim/outcome missing-scenario)))
      (is (false? (get-in missing-scenario [:claim/assertions 0 :scenario/present?]))))
    (testing "no results at all is not-exercised, never a pass"
      (is (= :not-exercised
             (:claim/outcome (claims/evaluate-claim :claim/reversal-reviewer-due-process
                                                    {:benchmark/results []}
                                                    :low evaluators)))))))

(deftest every-reversal-claim-covers-its-registered-scenarios
  (let [evaluators (sew-claims/evaluators)]
    (doseq [[claim-id scenario-ids] sew-claims/reversal-claim-coverage]
      (let [results (mapv #(reversal-result % {}) scenario-ids)
            outcome (claims/evaluate-claim claim-id {:benchmark/results results}
                                           :low evaluators)]
        (is (= :pass (:claim/outcome outcome)) (str claim-id))
        (is (= (count scenario-ids) (count (:claim/assertions outcome))))))))

(deftest appeal-decision-rationality-checks-per-regime-verdicts
  (let [evaluators (sew-claims/evaluators)
        good [(appeal-result "S-DR-097-appeal-ev-safe-calibrated" :pass)
              (appeal-result "S-DR-098-appeal-ev-under-deterred" :fail)
              (appeal-result "S-DR-099-appeal-ev-correct-blocked" :fail)]
        flipped (assoc good 1 (appeal-result "S-DR-098-appeal-ev-under-deterred" :pass))
        run (fn [results]
              (claims/evaluate-claim :claim/appeal-decision-rationality
                                     {:benchmark/results results} :low evaluators))]
    (is (= :pass (:claim/outcome (run good))))
    (testing "negative control: a wrong verdict fails the claim"
      (is (= :fail (:claim/outcome (run flipped))))
      (is (= [:appeal-ev-equilibrium-mismatch] (:claim/evidence (run flipped)))))))

(deftest missing-evaluator-fails-explicitly
  (testing "negative control: PRF refuses to evaluate a Sew claim without the Sew evaluators"
    (let [manifest {:benchmark/claims [{:claim/id :claim/vindication-stability}]}
          e (try (claims/evaluate-manifest-claims manifest [{}])
                 nil
                 (catch clojure.lang.ExceptionInfo e e))]
      (is (= :benchmark.claims/missing-evaluator (:reason (ex-data e))))))
  (testing "the Sew registry is accepted by PRF validation (no shadowing of built-ins)"
    (is (map? (claims/validate-evaluators! (sew-claims/evaluators))))))

(deftest reversal-slashing-manifest-claims-are-all-resolvable
  (let [manifest (with-open [r (java.io.PushbackReader.
                                (io/reader (io/resource "benchmarks/packs/sew/reversal-slashing-v1.edn")))]
                   (edn/read r))
        evaluators (sew-claims/evaluators)]
    (is (seq (:benchmark/claims manifest)))
    (doseq [claim-id (map claims/claim-ref->id (claims/normalize-claim-refs (:benchmark/claims manifest)))]
      (is (some? (claims/evaluator-resolver claim-id evaluators))
          (str "no evaluator for " claim-id)))))

(deftest evaluator-source-is-hash-pinned
  (let [pin (edn/read-string (slurp (io/resource "sew/claim-evaluators-pin.edn")))
        source (io/resource (:source pin))
        digest (java.security.MessageDigest/getInstance "SHA-256")
        actual (format "%064x" (BigInteger. 1 (.digest digest (.getBytes (slurp source) "UTF-8"))))]
    (is (some? source))
    (is (= (:sha256 pin) actual)
        "claim_evaluators.clj changed: review the change and update resources/sew/claim-evaluators-pin.edn")))

(defn- claim-ids [x]
  (set (for [n (tree-seq coll? seq x) :when (and (map? n) (:claim/id n)) :let [id (:claim/id n)]] id)))

(deftest prf-application-owned-bindings-resolve-in-sew-pack-registry
  (let [registry (edn/read-string (slurp (io/resource "evaluation/benchmarks/public-headline-claims.edn")))
        pack (edn/read-string (slurp (io/resource "benchmarks/packs/sew/registry.edn")))
        entries (into {} (map (juxt :benchmark/id identity)) (:benchmarks pack))
        bindings (for [c (:claims registry) b (:benchmark/claims c)
                       :when (or (= :application (:manifest/owner b))
                                 (contains? claims/application-evaluated-claims (:evaluator/id c)))]
                   (assoc b :phc (:claim/id c)))]
    (is (seq bindings))
    (doseq [{:benchmark/keys [id] :keys [claims phc manifest/owner]} bindings]
      (testing (str phc " " id)
        (let [entry (get entries id)]
          (is (some? entry) "benchmark id is registered in Sew's pack registry")
          (when entry
            (let [m (edn/read-string (slurp (io/resource (str "benchmarks/packs/sew/" (:benchmark/file entry)))))]
              (is (= id (:benchmark/id m)))
              (doseq [cid claims]
                (is (contains? (claim-ids m) cid)
                    (str cid " is declared in the Sew manifest for " id))))))
        (when (= :application owner)
          (is (contains? (:application/manifests registry) id)
              "application-owned binding is on PRF's allowlist"))))
    (doseq [id (keys (:application/manifests registry))]
      (is (contains? entries id) (str id " allowlisted by PRF resolves in Sew")))))

(deftest active-sew-pack-validates-with-sew-evaluators-supplied
  (let [manifest (edn/read-string
                  (slurp (io/resource "benchmarks/packs/sew/reversal-slashing-v1.edn")))
        known (set (coverage/claim-ids manifest))]
    (testing "negative control: PRF alone cannot run the Sew claims"
      (is (contains? (set (coverage/active-benchmark-errors manifest known))
                     :active/unrunnable-required-claims)))
    (testing "with Sew's evaluators supplied the active pack has no lifecycle errors"
      (is (empty? (coverage/active-benchmark-errors
                   manifest known {:evaluators (sew-claims/evaluators)}))))))
