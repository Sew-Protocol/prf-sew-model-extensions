(ns resolver-sim.protocols.sew.pro-rata-application-test-runner
  (:require [resolver-sim.protocols.sew.test-support.operation-resolution :as operation-resolution]
            [clojure.test :as test]
            ;; This package's compatibility tests exercise the opt-in economics
            ;; capability, whose provider registers itself when loaded.
            [resolver-sim.protocols.sew.pro-rata.economics-extension]
            [resolver-sim.adapters.sew.aggregate-held-credit-test]
            [resolver-sim.adapters.sew.aggregate-held-credit-numeric-realization-test]
            [resolver-sim.pro-rata.realized-allocation-aggregate-held-credit-test]
            [resolver-sim.protocols.sew.apply-slash-distribution-test]
            [resolver-sim.protocols.sew.pro-rata-commitment-stack-conformance-test]
            [resolver-sim.protocols.sew.pro-rata-application-test]))

(def ^:private test-namespaces
  '[resolver-sim.adapters.sew.aggregate-held-credit-test
    resolver-sim.adapters.sew.aggregate-held-credit-numeric-realization-test
    resolver-sim.pro-rata.realized-allocation-aggregate-held-credit-test
    resolver-sim.protocols.sew.apply-slash-distribution-test
    resolver-sim.protocols.sew.pro-rata-commitment-stack-conformance-test
    resolver-sim.protocols.sew.pro-rata-application-test])

(defn -main [& _]
  (let [result (operation-resolution/run-with-selected-operation-resolution
           (fn [] (apply test/run-tests test-namespaces)))]
    (when (pos? (+ (:fail result) (:error result)))
      (System/exit 1))))
