(ns resolver-sim.protocols.sew.reference-validation-test-runner
  (:require [clojure.test :as test]
            [resolver-sim.protocols.sew.claim-evaluators-test]
            [resolver-sim.protocols.sew.reference-validation-suite-resource-test]
            [resolver-sim.protocols.sew.reference-trace-portability-test]
            [resolver-sim.trace.conformance.validators-test]
            [resolver-sim.protocols.sew.temporal-trace-artifact-test]
            [resolver-sim.protocols.sew.replay-batch-appeal-test]
            [resolver-sim.protocols.sew.replay-batch-sew-test]
            [resolver-sim.protocols.sew.replay-temporal-test]
            [resolver-sim.protocols.sew.scenario-resources-test]
            [resolver-sim.protocols.sew.suites-test]))

(defn -main [& _]
  (let [{:keys [fail error]}
        (test/run-tests 'resolver-sim.protocols.sew.claim-evaluators-test
                        'resolver-sim.protocols.sew.reference-validation-suite-resource-test
                        'resolver-sim.protocols.sew.reference-trace-portability-test
                        'resolver-sim.trace.conformance.validators-test
                        'resolver-sim.protocols.sew.temporal-trace-artifact-test
                        'resolver-sim.protocols.sew.replay-batch-appeal-test
                        'resolver-sim.protocols.sew.replay-batch-sew-test
                        'resolver-sim.protocols.sew.replay-temporal-test
                        'resolver-sim.protocols.sew.scenario-resources-test
                        'resolver-sim.protocols.sew.suites-test)]
    (System/exit (+ fail error))))
