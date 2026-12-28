(ns resolver-sim.protocols.sew.host
  "Sew's explicit application wiring for PRF. PRF takes these functions as
   options (`:host/opts`, or keys on a run context); it never looks them up by
   name or from a registry. Sew entry points pass `host-opts` when they call
   PRF commands."
  (:require [resolver-sim.cli.dispatch :as dispatch]
            [resolver-sim.commands.scenario :as scenario]
            [resolver-sim.protocols.sew.claimable-classification :as claimable-classification]))

(def host-opts
  "Options PRF commands need from the Sew application."
  {:claimable-classification-fns {"sew-v1" claimable-classification/build-document}})

(defn run-cli
  "Dispatch PRF CLI `args` with Sew's host options. Returns an exit code."
  [args]
  (dispatch/run (vec args) host-opts))

(defn run-scenario-main
  "Run the single-scenario command with Sew's host options; prints the result
   and returns it."
  [args]
  (scenario/run-main! (vec args) host-opts))

(defn -main
  "`clojure -M -m resolver-sim.protocols.sew.host run-scenario <scenario> ...`
   behaves like `resolver-sim.commands.scenario/-main` with Sew wired in; any
   other first argument is dispatched as a PRF CLI command."
  [& args]
  (if (= "run-scenario-only" (first args))
    (System/exit (:exit-code (run-scenario-main (rest args))))
    (System/exit (run-cli args))))
