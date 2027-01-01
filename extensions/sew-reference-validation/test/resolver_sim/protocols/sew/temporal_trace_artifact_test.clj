(ns resolver-sim.protocols.sew.temporal-trace-artifact-test
  "Temporal rule metadata survives trace export (moved from the PRF framework tests)."
  (:require [clojure.test :refer [deftest is testing]]
            [resolver-sim.protocols.sew :as sew]
            [resolver-sim.protocols.sew.io.trace-export :as trace-export]
            [resolver-sim.protocols.sew.operation-selection :as operation-selection]))

(deftest temporal-rule-metadata-propagates-to-trace-artifact
  (testing "exported trace artifact preserves temporal rule id on rejected step"
    (let [scenario {:scenario-id "sew-appeal-window-artifact"
                    :id "S-Temporal-Sew-Appeal-Artifact"
                    :schema-version "1.1"
                    :scenario-author "@test"
                    :title "Sew appeal window artifact propagation"
                    :purpose :adversarial-robustness
                    :expectations {:terminal [{:name :trace-produced :equals true}]}
                    :initial-block-time 1000
                    :agents [{:id "buyer" :address "0xbuyer" :strategy "honest"}
                             {:id "seller" :address "0xseller" :strategy "honest"}
                             {:id "l0resolver" :address "0xl0" :role "resolver"}
                             {:id "keeper" :address "0xkeeper" :role "keeper"}]
                    :protocol-params {:resolver-fee-bps 150
                                      :resolution-module "0xkleros-proxy"
                                      :escalation-resolvers {"0" "0xl0"}
                                      :appeal-window-duration 60
                                      :max-dispute-duration 2592000}
                    :options {:flags {:temporal-enabled? true}}
                    :events [{:seq 0 :time 1000 :agent "buyer" :action "create_escrow"
                              :params {:token "USDC" :to "0xseller" :amount 6000}}
                             {:seq 1 :time 1060 :agent "buyer" :action "raise_dispute"
                              :params {:workflow-id 0}}
                             {:seq 2 :time 1120 :agent "l0resolver" :action "execute_resolution"
                              :params {:workflow-id 0 :is-release true :resolution-hash "0xl0hash"}}
                             {:seq 3 :time 1130 :agent "keeper" :action "execute_pending_settlement"
                              :params {:workflow-id 0}}]}
          result  (sew/replay-with-sew-protocol
                   (operation-selection/selected-scenario scenario))
          fixture (trace-export/export-trace-fixture result scenario)
          step    (some #(when (= 3 (:seq %)) %) (:steps fixture))]
      (is (= true (get-in step [:expected :reverted])))
      (is (= "appeal-window-not-expired" (get-in step [:expected :error])))
      (is (= "appeal-window-open" (get-in step [:attributes :temporal_rule_id]))))))
