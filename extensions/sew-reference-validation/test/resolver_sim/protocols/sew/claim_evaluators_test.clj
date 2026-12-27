(ns resolver-sim.protocols.sew.claim-evaluators-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [resolver-sim.benchmark.claims :as claims]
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
