(ns resolver-sim.benchmark.report-sew-test
  "Report tests for the Sew benchmark packs moved from PRF prf-core.

   Moved from the PRF repository (benchmark/report_test.clj): the shortfall
   allocation and protocol robustness packs score Sew-owned scenarios, so their
   pack manifests, scoring rows and fixture evidence bundles live with Sew. The
   generic report-building tests remain in PRF and run on a PRF yield-v1 pack."
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is testing]]
            [resolver-sim.benchmark.integrity :as integrity]
            [resolver-sim.benchmark.report :as rpt]))

(def ^:private sew-resources
  "Sew benchmark resources, relative to the integration-tests project root."
  "../../packages/sew-protocol-model/resources/benchmarks")

(defn- sew-pack [pack-name]
  (str sew-resources "/packs/sew/" pack-name ".edn"))

(defn- temp-evidence-file
  "Create a temporary EDN file with the given evidence map, returning the path."
  [evidence]
  (let [f (doto (java.io.File/createTempFile "bundle-" ".edn")
            .deleteOnExit)]
    (spit f (pr-str evidence))
    (.getAbsolutePath f)))

(defn- commit-bundle
  "Attach a valid :bundle-root :evidence/hash so build-report's integrity gate
   accepts the bundle using the same canonical commitment function as the runner."
  [evidence]
  (assoc evidence :evidence/hash (integrity/bundle-root-hash evidence)))

(defn- make-evidence
  "Build a minimal evidence map from a benchmark pack file path, committed
   with a valid :evidence/hash."
  [benchmark-path scenario-results & {:keys [claim-results metrics reproduce env inv-summary]
                                      :or {claim-results []
                                           metrics {:total 0 :passed 0}
                                           reproduce {:command "bb benchmark:reproduce"}
                                           env {:os-name "Linux" :os-version "test" :java-version "test"}
                                           inv-summary {:per-invariant {} :total-checks 0 :passed-checks 0 :all-pass? true}}}]
  (let [evidence {:benchmark (edn/read-string (slurp benchmark-path))
                  :environment env
                  :results scenario-results
                  :claim-results claim-results
                  :metrics metrics
                  :reproduce reproduce
                  :invariant-summary inv-summary}]
    (commit-bundle evidence)))

(deftest build-report-shortfall-allocation-v0-creates-report
  (let [ev (make-evidence (sew-pack "shortfall-allocation-v0")
                          [{:scenario/id "S-DR-043-payout-shortfall-deferred"
                            :file "evaluation/scenarios/S-DR-043-payout-shortfall-deferred.json"
                            :outcome :pass
                            :scenario/evidence-root "aabbcc"}
                           {:scenario/id "S103_negative-yield-shortfall-cascade"
                            :file "evaluation/scenarios/S103_negative-yield-shortfall-cascade.json"
                            :outcome :pass
                            :scenario/evidence-root "ddeeff"}
                           {:scenario/id "S104_resolver-stake-shortfall"
                            :file "evaluation/scenarios/S104_resolver-stake-shortfall.json"
                            :outcome :fail
                            :scenario/evidence-root "gghhii"}]
                          :metrics {:total 3 :passed 2})
        evidence-path (temp-evidence-file ev)
        report (rpt/build-report evidence-path
                                 "evaluation/benchmarks/concepts/shortfall-allocation-v0.edn"
                                 (str sew-resources "/scoring/sew-shortfall-allocation-v0.edn"))]
    (testing "report structure"
      (is (= :benchmark/prf-shortfall-allocation-v0 (:benchmark/id report)))
      (is (= :domain/protocol-value-conservation (:benchmark/domain report)))
      (is (string? (:benchmark/domain-description report)))
      (is (= [:concept/conservation] (:benchmark/framework-concepts report)))
      (is (= [{:concept/id :robustness/protocol-value-conservation
               :concept/source :benchmark-local}
              {:concept/id :allocation/partial-fill
               :concept/source :benchmark-local}
              {:concept/id :allocation/shortfall
               :concept/source :benchmark-local}
              {:concept/id :allocation/stake-liquidity-blocking
               :concept/source :benchmark-local}
              {:concept/id :allocation/redistribution-fairness
               :concept/source :global}
              {:concept/id :consensus/evidence
               :concept/source :global}
              {:concept/id :consensus/finality
               :concept/source :global}
              {:concept/id :verifiable-assurance/forensic-confidence
               :concept/source :global}]
             (mapv #(select-keys % [:concept/id :concept/source])
                   (:benchmark/concepts report))))
      (is (= {:concept/id :robustness/protocol-value-conservation
              :concept/source :benchmark-local
              :concept/title "Protocol value conservation and allocation"
              :concept/framework-concepts [:concept/conservation]}
             (first (:benchmark/concept-summary report))))
      (is (= 3 (:total-scenarios report)))
      (is (= 2 (:passed-scenarios report)))
      (is (= false (:all-pass? report))))
    (testing "dimension structure"
      (is (= 4 (count (:dimensions report))))
      (is (= "S-DR-043-payout-shortfall-deferred"
             (get-in report [:dimensions 0 :scenario/id])))
      (is (= :allocation/partial-fill
             (get-in report [:dimensions 0 :dimension])))
      (is (= false (get-in report [:dimensions 3 :scenario/pass?]))))
    (testing "scoring classification"
      (let [cls (:scoring/classification report)]
        (is (string? (:classification-label cls)))
        (is (re-find #"(?i)replay" (:classification-label cls)))))))

(deftest build-report-shortfall-allocation-v0-all-pass
  (let [ev (make-evidence (sew-pack "shortfall-allocation-v0")
                          [{:scenario/id "S-DR-043-payout-shortfall-deferred"
                            :file "evaluation/scenarios/S-DR-043-payout-shortfall-deferred.json"
                            :outcome :pass
                            :scenario/evidence-root "aabbcc"}
                           {:scenario/id "S82_shortfall-recovery-cycle"
                            :file "evaluation/scenarios/S82_shortfall-recovery-cycle.json"
                            :outcome :pass
                            :scenario/evidence-root "bbccdd"}
                           {:scenario/id "S103_negative-yield-shortfall-cascade"
                            :file "evaluation/scenarios/S103_negative-yield-shortfall-cascade.json"
                            :outcome :pass
                            :scenario/evidence-root "ddeeff"}
                           {:scenario/id "S104_resolver-stake-shortfall"
                            :file "evaluation/scenarios/S104_resolver-stake-shortfall.json"
                            :outcome :pass
                            :scenario/evidence-root "gghhii"}]
                          :metrics {:total 4 :passed 4})
        evidence-path (temp-evidence-file ev)
        report (rpt/build-report evidence-path
                                 "evaluation/benchmarks/concepts/shortfall-allocation-v0.edn"
                                 (str sew-resources "/scoring/sew-shortfall-allocation-v0.edn"))]
    (is (:all-pass? report))
    (is (every? :pass-condition-met? (:dimensions report)))))

(deftest resolve-report-resolves-from-evidence-bundle
  (let [ev (make-evidence (sew-pack "protocol-robustness-v0")
                          [{:scenario/id "malicious-resolver-verdict-v1"
                            :file "evaluation/scenarios/S25_profit-maximizer-slash-lifecycle.json"
                            :outcome :pass
                            :scenario/evidence-root "abc"}
                           {:scenario/id "dispute-flooding-v1"
                            :file "evaluation/scenarios/S62_resolver-throughput-exhaustion.json"
                            :outcome :pass
                            :scenario/evidence-root "def"}
                           {:scenario/id "autopush-settlement-v1"
                            :file "evaluation/scenarios/S05_pending-settlement-execute.json"
                            :outcome :pass
                            :scenario/evidence-root "ghi"}]
                          :metrics {:total 3 :passed 3})
        evidence-path (temp-evidence-file ev)
        report (rpt/resolve-report evidence-path)]
    (is (= :benchmark/prf-protocol-robustness-v0 (:benchmark/id report)))
    (is (:all-pass? report))
    (is (= 3 (count (:dimensions report))))))

(deftest resolve-report-resolves-shortfall-from-bundle
  (let [ev (make-evidence (sew-pack "shortfall-allocation-v0")
                          [{:scenario/id "S-DR-043-payout-shortfall-deferred"
                            :file "evaluation/scenarios/S-DR-043-payout-shortfall-deferred.json"
                            :outcome :pass
                            :scenario/evidence-root "abc"}]
                          :metrics {:total 1 :passed 1})
        evidence-path (temp-evidence-file ev)
        report (rpt/resolve-report evidence-path)]
    (is (= :benchmark/prf-shortfall-allocation-v0 (:benchmark/id report)))
    (is (= :domain/protocol-value-conservation (:benchmark/domain report)))
    (is (some #(= {:concept/id :robustness/protocol-value-conservation
                   :concept/source :benchmark-local}
                  (select-keys % [:concept/id :concept/source]))
              (:benchmark/concepts report)))
    (is (= {:concept/id :robustness/protocol-value-conservation
            :concept/source :benchmark-local
            :concept/title "Protocol value conservation and allocation"
            :concept/framework-concepts [:concept/conservation]}
           (first (:benchmark/concept-summary report))))
    (is (= [:concept/conservation] (:benchmark/framework-concepts report)))
    (is (:all-pass? report))))

(defn- evidence-bundle-path
  [pack-name]
  (str "data/fixtures/benchmark-reports/" pack-name ".evidence.edn"))

(defn- report-fixture
  [pack-name]
  (edn/read-string (slurp (str "data/fixtures/benchmark-reports/" pack-name ".report.edn"))))

(deftest e2e-protocol-robustness-resolve-report
  (let [evidence-path (evidence-bundle-path "protocol-robustness-v0")
        report (rpt/resolve-report evidence-path)]
    (testing "basic structure"
      (is (= :benchmark/prf-protocol-robustness-v0 (:benchmark/id report)))
      (is (string? (:purpose report)))
      (is (integer? (:total-scenarios report)))
      (is (integer? (:passed-scenarios report)))
      (is (some? (:all-pass? report))))
    (testing "evidence traceability"
      (is (string? (:evidence/hash report)))
      (is (map? (:reproduce report)))
      (is (map? (:environment report))))
    (testing "scoring classification"
      (let [cls (:scoring/classification report)]
        (is (map? cls))
        (is (string? (:classification-label cls)))
        (is (string? (:scoring/summary cls)))))
    (testing "claim status"
      (is (contains? #{:pass :partial :declared-not-verified :none}
                     (:claim/status report)))
      (is (some? (:claim-results report))))
    (testing "dimensions"
      (is (vector? (:dimensions report)))
      (is (pos? (count (:dimensions report))))
      (doseq [d (:dimensions report)]
        (is (keyword? (:dimension d)))
        (is (string? (:scenario/id d)))
        (is (contains? #{:pass :fail nil} (:outcome d)))
        (is (some? (:concept/title d))  ;; concept enrichment from concept file
            (str "concept/title missing for " (:dimension d)))))
    (testing "invariant summary"
      (is (map? (:invariant-summary report))))))

(deftest e2e-protocol-robustness-report-fields-match-expectations
  (let [evidence-path (evidence-bundle-path "protocol-robustness-v0")
        report (rpt/resolve-report evidence-path)
        expected (report-fixture "protocol-robustness-v0")]
    (is (= (:benchmark/id report) (:benchmark/id expected)))
    (is (= (:total-scenarios report) (:total-scenarios expected)))
    (is (= (:passed-scenarios report) (:passed-scenarios expected)))
    (is (= (:all-pass? report) (:all-pass? expected)))
    (is (= (count (:dimensions report)) (count (:dimensions expected))))))

(deftest e2e-shortfall-allocation-resolve-report
  (let [evidence-path (evidence-bundle-path "shortfall-allocation-v0")
        report (rpt/resolve-report evidence-path)]
    (testing "basic structure"
      (is (= :benchmark/prf-shortfall-allocation-v0 (:benchmark/id report)))
      (is (integer? (:total-scenarios report)))
      (is (integer? (:passed-scenarios report)))
      (is (some? (:all-pass? report))))
    (testing "dimensions resolve with concepts"
      (is (vector? (:dimensions report)))
      (is (pos? (count (:dimensions report))))
      (doseq [d (:dimensions report)]
        (is (keyword? (:dimension d)))
        (is (some? (:concept/title d))
            (str "concept/title missing for " (:dimension d)))))
    (testing "scoring classification"
      (let [cls (:scoring/classification report)]
        (is (map? cls))
        (is (string? (:classification-label cls)))))
    (testing "auto-resolution worked"
      (is (= (:benchmark/id report) :benchmark/prf-shortfall-allocation-v0))
      (is (pos? (count (:dimensions report)))))))

(deftest e2e-shortfall-allocation-report-fields-match-expectations
  (let [evidence-path (evidence-bundle-path "shortfall-allocation-v0")
        report (rpt/resolve-report evidence-path)
        expected (report-fixture "shortfall-allocation-v0")]
    (is (= (:benchmark/id report) (:benchmark/id expected)))
    (is (= (count (:dimensions report)) (count (:dimensions expected))))))

