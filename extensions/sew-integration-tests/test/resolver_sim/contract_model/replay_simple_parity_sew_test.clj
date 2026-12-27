(ns resolver-sim.contract-model.replay-simple-parity-sew-test
  "Parity between simple-replay and replay-events on real Sew scenarios.

   Moved from the PRF repository (replay_simple_parity_test.clj, section 9
   \"Real Sew scenario parity\"): these tests exercise the Sew protocol and
   Sew-owned scenarios, so they belong with Sew. The generic dummy-protocol
   parity tests remain in PRF."
  (:require [clojure.test :refer [deftest is]]
            [resolver-sim.contract-model.replay :as replay]
            [resolver-sim.protocols.sew :as sew]
            [resolver-sim.hash.canonical :as hc]
            [resolver-sim.io.scenarios :as io-scenarios]))

;; ===========================================================================
;; Helpers (copied unchanged from the PRF test)
;; ===========================================================================

(defn- terminal-world-hash
  "Canonical semantic hash of the terminal valid world, when replay produced one."
  [result]
  (when-let [world (:last-valid-world result)]
    (hc/hash-with-intent {:hash/intent :world-structure} world)))

(defn- compare-results
  "Compare simple-replay and replay-events for semantic equivalence.
   Returns nil when equivalent, or a description of the first difference."
  [simple-result events-result]
  (cond
    (not= (:outcome simple-result) (:outcome events-result))
    (str "outcome differs: simple=" (:outcome simple-result) " events=" (:outcome events-result))

    (not= (:halt-reason simple-result) (:halt-reason events-result))
    (str "halt-reason differs: simple=" (:halt-reason simple-result) " events=" (:halt-reason events-result))

    (not= (:events-processed simple-result) (:events-processed events-result))
    (str "events-processed differs: simple=" (:events-processed simple-result) " events=" (:events-processed events-result))

    (not= (mapv (juxt :seq :result :error) (:trace simple-result))
          (mapv (juxt :seq :result :error) (:trace events-result)))
    (str "trace (seq/result/error) differs")

    (not= (mapv :projection-hash (:trace simple-result))
          (mapv :projection-hash (:trace events-result)))
    (str "per-step projection hashes differ")

    (not= (:metrics simple-result) (:metrics events-result))
    (str "metrics differ")

    (not= (terminal-world-hash simple-result)
          (terminal-world-hash events-result))
    (str "terminal world hash differs")

    :else nil))

;; ===========================================================================
;; Real Sew scenario parity
;; ===========================================================================


(deftest parity-sew-basic-escrow-release
  (let [scenario (io-scenarios/load-scenario-file "evaluation/scenarios/edn/S-DR-001-basic-release-ruling.edn")
        protocol sew/protocol
        simple-result (replay/simple-replay protocol scenario)
        events-result (replay/replay-events protocol scenario {:minimal true})
        diff (compare-results simple-result events-result)]
    (if diff
      (do (println "PARITY FAIL (sew-basic):" diff) (is false diff))
      (is (= :pass (:outcome simple-result))
          "S-DR-001 basic release passes under simple-replay"))))

(deftest parity-sew-expected-error-scenario
  (let [scenario (io-scenarios/load-scenario-file "evaluation/scenarios/edn/S-DR-003-duplicate-dispute-rejected.edn")
        protocol sew/protocol
        simple-result (replay/simple-replay protocol scenario)
        events-result (replay/replay-events protocol scenario {:minimal true})
        diff (compare-results simple-result events-result)]
    (if diff
      (do (println "PARITY FAIL (sew-expected-error):" diff) (is false diff))
      (is (= :pass (:outcome simple-result))
          "S-DR-003 passes (expected errors matched)"))))

(deftest parity-sew-rich-scenario
  (let [scenario (io-scenarios/load-scenario-file "evaluation/scenarios/edn/S-DR-030-biased-resolver-appealed.edn")
        protocol sew/protocol
        simple-result (replay/simple-replay protocol scenario)
        events-result (replay/replay-events protocol scenario {:minimal true})
        diff (compare-results simple-result events-result)]
    (if diff
      (do (println "PARITY FAIL (sew-rich):" diff) (is false diff))
      (is (some? (:outcome simple-result))
          "S-DR-030 runs under simple-replay"))))
