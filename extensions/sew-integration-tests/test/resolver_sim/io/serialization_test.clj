(ns resolver-sim.io.serialization-test
  (:require [resolver-sim.test-support.prf-data :as prf-data]
            [clojure.data.json :as json]
            [clojure.test :refer [deftest is testing]]
            [resolver-sim.io.scenarios :as io-sc]
            [resolver-sim.io.serialization :as ser]
            [resolver-sim.protocols.sew :as sew]
            [resolver-sim.scenario.normalize :as normalize]
            [resolver-sim.protocols.sew.invariant-scenarios.baseline :as baseline]))

(deftest serialize-replay-result-with-yield-modules
  (testing "S19 replay result serializes (yield module ops are fns)"
    ;; S19 is Sew-owned: its definition lives in the Sew invariant scenarios,
    ;; not in the PRF EDN copy.
    (let [scenario (normalize/normalize-scenario baseline/s19)
          result   (sew/replay-with-sew-protocol scenario)
          json-str (ser/serialize-artifact result {:pretty? true})
          parsed   (json/read-str json-str :key-fn keyword)]
      (is (string? json-str))
      (is (= "pass" (:outcome parsed)))
      (is (pos? (count (:trace parsed)))))))
