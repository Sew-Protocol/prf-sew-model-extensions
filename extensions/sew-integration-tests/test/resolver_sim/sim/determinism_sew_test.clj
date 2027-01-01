(ns resolver-sim.sim.determinism-sew-test
  "Proves that run-suite produces bit-identical results across two consecutive
   runs of the Sew all-invariants suite.

   Moved from the PRF repository (sim/determinism_test.clj): the suite runs the
   Sew protocol over Sew-owned scenarios. The generic replay-idempotence test
   remains in PRF."
  (:require [clojure.test :refer [deftest is]]
            [resolver-sim.io.fixtures :as fixtures]
            [resolver-sim.protocols.sew :as sew]))

(deftest all-invariants-suite-is-deterministic
  (let [protocol sew/protocol
        result-1 (fixtures/run-suite-from-key :suites/all-invariants nil protocol {:silent? true})
        result-2 (fixtures/run-suite-from-key :suites/all-invariants nil protocol {:silent? true})]
    (is (= (dissoc result-1 :elapsed-ms)
           (dissoc result-2 :elapsed-ms))
        "Suite results differ between runs — replay engine has a non-deterministic code path")))
