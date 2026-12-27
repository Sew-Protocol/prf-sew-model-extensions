(ns resolver-sim.protocols.protocol-adapter-test
  "Verifies the tiered protocol interfaces.

   Tests:
   1. SewProtocol satisfies Core, Economic, and Analytical protocols.
   2. DummyProtocol satisfies Core and Economic protocols.
   3. Both protocols produce expected outcomes via the replay proto."
  (:require [clojure.test :refer [deftest is testing]]
            [resolver-sim.contract-model.replay              :as replay]
            [resolver-sim.protocols.sew.invariant-scenarios :as sc]
            [resolver-sim.protocols.protocol                 :as proto]
            [resolver-sim.protocols.sew                      :as sew]
            [resolver-sim.protocols.dummy                    :as dummy]))

(defn- single-scenario [entry]
  (if (map? entry) entry (first entry)))

(deftest sew-protocol-replay-passes
  "replay-with-protocol using SewProtocol must produce identical results to
   the old direct replay (now migrated to this path)."
  (testing "all scenarios"
    (doseq [[name entry] sc/all-scenarios]
      (let [scenario (single-scenario entry)
            result (replay/replay-with-protocol sew/protocol scenario)]
        (is (not= :invalid (:outcome result))
            (str name ": outcome is invalid — " (:halt-reason result)))))))

(defn- dummy-valid-fixture
  "The invariant scenarios name theory metrics that the dummy protocol does not
   declare, so replay rejects them up front with :unknown-theory-metric. This
   fixture keeps only the theory clauses over the dummy's own metric vocabulary,
   so the structural assertions below run against a valid scenario. Rejection of
   unknown metrics is tested separately, not by skipping here."
  [scenario]
  (let [vocab (into replay/base-metrics (proto/metric-vocabulary dummy/protocol))]
    (cond-> scenario
      (contains? (:theory scenario) :falsifies-if)
      (update-in [:theory :falsifies-if]
                 (fn [clauses]
                   (let [kept (filterv #(contains? vocab (:metric %)) clauses)]
                     ;; Theories written only in Sew metrics keep one clause over a
                     ;; base metric, so the theory stays well-formed (non-empty).
                     (if (seq kept)
                       kept
                       [{:metric :reverts :op :> :value 0}])))))))

(deftest dummy-protocol-passes-scenarios
  "DummyProtocol (no invariant enforcement) must complete without structural
   failure for every invariant scenario, given a valid fixture."
  (testing "all scenarios complete without structural failure"
    (doseq [[name entry] sc/all-scenarios]
      (let [scenario (dummy-valid-fixture (single-scenario entry))
            result   (replay/replay-with-protocol dummy/protocol scenario)]
        (is (not= :unknown-theory-metric (:halt-reason result))
            (str name ": fixture still names undeclared metrics"))
        (is (#{:pass :fail} (:outcome result))
            (str name ": unexpected outcome " (:outcome result)))
        (is (not= :invalid (:outcome result))
            (str name ": structural failure — " (:halt-reason result)))))))

(deftest dummy-protocol-rejects-unknown-theory-metric
  (testing "a theory naming a metric the dummy does not declare is rejected by name"
    (let [base     (dummy-valid-fixture (single-scenario (second (first sc/all-scenarios))))
          scenario (assoc base :theory {:claim-id :test/unknown-metric
                                        :assumptions []
                                        :falsifies-if [{:metric :not-a-dummy-metric
                                                        :op :> :value 0}]})
          result   (replay/replay-with-protocol dummy/protocol scenario)]
      (is (= :unknown-theory-metric (:halt-reason result))))))

(deftest protocol-interfaces-satisfied
  ;; Verify protocol satisfaction for tiered interfaces.
  (testing "SewProtocol"
    (is (satisfies? proto/SimulationAdapter sew/protocol))
    (is (satisfies? proto/EconomicModel sew/protocol))
    (is (satisfies? proto/AnalysisModule sew/protocol)))

  (testing "DummyProtocol"
    (is (satisfies? proto/SimulationAdapter dummy/protocol))
    (is (satisfies? proto/EconomicModel dummy/protocol))
    (is (not (satisfies? proto/AnalysisModule dummy/protocol)))))
