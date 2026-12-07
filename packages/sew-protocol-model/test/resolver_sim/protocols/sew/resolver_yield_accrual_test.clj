(ns resolver-sim.protocols.sew.resolver-yield-accrual-test
  (:require [clojure.test :refer [deftest is]]
            [resolver-sim.io.scenarios :as scenario-io]
            [resolver-sim.protocols.sew :as sew]
            [resolver-sim.scenario.normalize :as normalize]
            [resolver-sim.contract-model.replay :as replay]))

(def ^:private scenario-path
  "scenarios/edn/S110_resolver-yield-accrual.edn")

(deftest resolver-stake-yield-accrues-and-settles
  (let [scenario (-> scenario-path scenario-io/load-scenario-file normalize/normalize-scenario)
        result (replay/replay-with-protocol sew/protocol scenario)
        world (:world result)]
    (is (= :pass (:outcome result)))
    (is (zero? (get-in result [:metrics :invariant-violations])))
    (is (= 400 (get-in world [:total-withdrawn :USDC])))
    (is (= 400 (get-in world [:total-yield-generated :USDC])))))
