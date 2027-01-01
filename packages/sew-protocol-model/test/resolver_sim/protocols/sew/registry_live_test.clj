(ns resolver-sim.protocols.sew.registry-live-test
  (:require [clojure.test :refer [deftest is testing]]
            [resolver-sim.registry.live :as live]
            [resolver-sim.protocols.sew.live-registry]))

(deftest reads-resolver-stakes-from-world
  (testing "the Sew adapter registers resolver stakes as a world-backed registry"
    (let [world {:resolver-stakes {"0xabc" 1000 "0xdef" 500}}
          result (live/read-live-registry :sew-resolver world)]
      (is (= :sew-resolver (:registry/type result)))
      (is (= :live (:registry/source result)))
      (is (= {"0xabc" 1000 "0xdef" 500} (:registry/content result)))
      (is (contains? (set (live/list-registry-types)) :sew-resolver)))))
