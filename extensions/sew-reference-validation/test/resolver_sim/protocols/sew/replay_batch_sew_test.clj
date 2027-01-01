(ns resolver-sim.protocols.sew.replay-batch-sew-test
  "Sew-specific batch replay behaviour, moved from the PRF framework tests."
  (:require [clojure.test :refer [deftest is testing]]
            [resolver-sim.protocols.sew :as sew]
            [resolver-sim.protocols.sew.replay-support :as support]))

(deftest sew-auto-cancel-batch-no-conflict
  (testing "Two auto-cancel-disputed for different workflows at same timestamp:
            both accepted ([:workflow wf-id] domains are distinct)"
    (let [scenario {:schema-version "1.0"
                    :id "batch-auto-cancel"
                    :scenario-id "batch-auto-cancel"
                    :title "Batch auto-cancel test"
                    :scenario-author "@test"
                    :purpose :regression
                    :initial-block-time 1000
                    :execution-mode :deterministic-batch
                    :agents [{:id "buyer0"  :address "0xb0" :strategy "honest"}
                             {:id "buyer1"  :address "0xb1" :strategy "honest"}
                             {:id "seller0" :address "0xs0" :strategy "honest"}
                             {:id "seller1" :address "0xs1" :strategy "honest"}
                             {:id "keeper"  :address "0xk"  :role "keeper"}]
                    :protocol-params {:resolver-fee-bps 0
                                      :appeal-window-duration 0
                                      :max-dispute-duration 300}
                    :events [{:seq 0  :time 1000 :agent "buyer0" :action "create_escrow"
                              :params {:token "USDC" :to "0xseller0" :amount 1000}}
                             {:seq 1  :time 1010 :agent "buyer1" :action "create_escrow"
                              :params {:token "DAI" :to "0xseller1" :amount 1000}}
                             {:seq 2  :time 1060 :agent "buyer0" :action "raise_dispute"
                              :params {:workflow-id 0}}
                             {:seq 3  :time 1070 :agent "buyer1" :action "raise_dispute"
                              :params {:workflow-id 1}}
                             ;; Both auto-cancel at the same timestamp (batch bucket)
                             ;; dispute-timeout = 1060 + 300 = 1360 (wf0), 1070 + 300 = 1370 (wf1)
                             {:seq 4  :time 1370 :agent "keeper" :action "auto_cancel_disputed"
                              :params {:workflow-id 0}}
                             {:seq 5  :time 1370 :agent "keeper" :action "auto_cancel_disputed"
                              :params {:workflow-id 1}}]
                    :theory {:claim-id :test/batch-auto-cancel
                             :assumptions []
                             :falsifies-if [{:metric :reverts :op :>= :value 0}]}}
          result (support/replay-selected scenario)
          e0 (some #(when (= 0 (:seq %)) %) (:trace result))
          e4 (some #(when (= 4 (:seq %)) %) (:trace result))
          e5 (some #(when (= 5 (:seq %)) %) (:trace result))
          batch-checkpoint (some #(when (= :post-batch (:invariant-phase %)) %) (:trace result))]
      (is (= :pass (:outcome result)) "scenario should pass")
      (is (= :ok (:result e0)) "escrow 0 created")
      (is (= :ok (:result e4)) "auto-cancel wf 0 accepted")
      (is (= :ok (:result e5)) "auto-cancel wf 1 accepted (no batch conflict)")
      (is (= :ok (:result batch-checkpoint)) "post-batch invariants pass")
      (is (= 0 (:batch-conflicts (:metrics result))) "no batch conflicts across all buckets"))))
