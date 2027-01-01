(ns resolver-sim.protocols.sew.with-bounty-test-runner
  (:require [resolver-sim.protocols.sew.test-support.operation-resolution :as operation-resolution]
            [clojure.test :as test]
            [resolver-sim.protocols.sew.with-bounty-contract-test]
            [resolver-sim.protocols.sew.with-bounty-test]))

(defn -main [& _]
  (let [result (operation-resolution/run-with-selected-operation-resolution
           (fn [] (test/run-tests
                'resolver-sim.protocols.sew.with-bounty-contract-test
                'resolver-sim.protocols.sew.with-bounty-test)))]
    (when (pos? (+ (:fail result) (:error result)))
      (System/exit 1))))
