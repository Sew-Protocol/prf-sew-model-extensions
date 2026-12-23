(ns resolver-sim.protocols.sew.settlement-attribution-test
  (:require [clojure.test :refer [deftest is]]
            [resolver-sim.protocols.sew.settlement-attribution :as attribution]))

(deftest settlement-projections-preserve-large-integers-and-reject-floats
  (let [large (bigint "922337203685477580812345")
        identity {:workflow-id "workflow-1"
                  :token :USDC
                  :direction :withdrawal
                  :filled large
                  :recipient "recipient-1"}
        adjustment-row {:held-adjustment/id "adjustment-1"
                        :amount large
                        :held/direction :withdrawal}]
    (is (string? (attribution/settlement-identity identity)))
    (is (string? (attribution/settlement-held-adjustment-set-root [adjustment-row])))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"exact integer"
                          (attribution/settlement-identity
                           (assoc identity :filled 1.5))))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"exact integer"
                          (attribution/settlement-held-adjustment-set-root
                           [(assoc adjustment-row :amount 1.5)])))))
