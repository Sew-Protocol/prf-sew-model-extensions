(ns resolver-sim.io.scenario-runner-cancellation-test
  (:require [clojure.test :refer [deftest is]]
            [resolver-sim.io.scenario-runner :as scenario-runner]
            [resolver-sim.protocols.sew :as sew]))

(defn- private-fn [symbol]
  (or (some-> (ns-resolve 'resolver-sim.io.scenario-runner symbol) deref)
      (throw (ex-info "scenario runner function is unavailable" {:symbol symbol}))))

(deftest trusted-cancellation-context-reaches-sew-replay
  (let [replay-fn (private-fn 'replay-fn-for-protocol)
        runtime {:deployment/root "trusted-deployment"
                 :store :trusted-store}
        observed (atom nil)]
    (with-redefs [sew/replay-with-sew-protocol
                  (fn [_scenario options]
                    (reset! observed options)
                    :replayed)]
      (is (= :replayed
             ((replay-fn "sew-v1" {:cancellation/execution runtime}) {}))))
    (is (= runtime (:cancellation/execution @observed)))))

(deftest cancellation-context-rejects-parallel-and-multi-entry-runs
  (let [execute-path (private-fn 'execute-path-run-request)
        cancellation-context {:cancellation/execution {:deployment/root "trusted"}}
        multi-entry {:scenario-run/request
                     {:entries [{:protocol "sew-v1"} {:protocol "sew-v1"}]}}
        parallel-single {:scenario-run/request
                         {:entries [{:protocol "sew-v1"}]}}
        multi-error (try
                      (execute-path multi-entry cancellation-context)
                      nil
                      (catch clojure.lang.ExceptionInfo error error))
        parallel-error (try
                         (execute-path parallel-single
                                       (assoc cancellation-context :parallel? true))
                         nil
                         (catch clojure.lang.ExceptionInfo error error))]
    (is (= :cancellation/replay-scope-invalid (:reason (ex-data multi-error))))
    (is (= :cancellation/replay-scope-invalid (:reason (ex-data parallel-error))))))

(deftest cancellation-context-rejects-registry-suite-entrypoint
  (let [error (try
                (scenario-runner/run-registry-suite
                 {:cancellation/execution {:deployment/root "trusted"}})
                nil
                (catch clojure.lang.ExceptionInfo error error))]
    (is (= :cancellation/replay-scope-invalid (:reason (ex-data error))))
    (is (= :run-registry-suite (:entrypoint (ex-data error))))))
