;; Deterministically exports the sew-reference-v1 trace fixtures from Sew's own
;; invariant scenario source. Two traces are CDRS v0.2 externally verifiable and
;; are conformance-validated at export. Five keeper-path traces use
;; automate_timed_actions, which the external verifier cannot replay, so they are
;; written as simulator-coverage fixtures and are not claimed as external-verifier
;; conformant.
;; Usage (from extensions/sew-integration-tests, so the Sew classpath is set):
;;   java -cp "$(clojure -Srepro -A:test -Spath)" clojure.main \
;;     ../sew-reference-validation/scripts/export_reference_traces.clj
(require '[resolver-sim.protocols.sew :as sew]
         '[resolver-sim.protocols.sew.operation-selection :as operation-selection]
         '[resolver-sim.protocols.sew.io.trace-export :as trace-export]
         '[resolver-sim.protocols.sew.invariant-scenarios.cancellation-extended :as cx])

(def external-verifier-scenarios
  '[s-extortion-unilateral-cancel s-extortion-unilateral-cancel-dual])

(def keeper-scenarios
  '[s-auto-cancel-time-via-keeper
    s-auto-cancel-time-boundary
    s-auto-cancel-time-orphaned-by-dispute
    s-same-timestamp-auto-cancel-vs-dispute
    s-same-timestamp-dispute-vs-auto-cancel])

(def out-root "../sew-reference-validation/resources/sew/reference-traces")

(defn- export! [sym dir validate?]
  (let [scenario (var-get (ns-resolve 'resolver-sim.protocols.sew.invariant-scenarios.cancellation-extended sym))
        result   (sew/replay-with-sew-protocol (operation-selection/selected-scenario scenario))
        fixture  (trace-export/export-trace-fixture result scenario)
        path     (str out-root "/" dir "/" (name sym) ".trace.json")]
    (if validate?
      (trace-export/write-fixture-file-validated! fixture path)
      (trace-export/write-fixture-file fixture path))
    (println (if validate? "external-verifier" "simulator-only") path)))

(doseq [s external-verifier-scenarios] (export! s "external-verifier" true))
(doseq [s keeper-scenarios] (export! s "keeper" false))
(shutdown-agents)
