(ns resolver-sim.protocols.sew.host
  "Sew's explicit application wiring for PRF. PRF takes these values as host
   options (`:capabilities`, `:claimable-classification-fns`, ...); it never
   looks them up by name, from a registry, or from the classpath. Sew entry
   points pass `host-opts` when they call PRF commands."
  (:require [resolver-sim.cli.dispatch :as dispatch]
            [resolver-sim.commands.scenario :as scenario]
            [resolver-sim.protocols.sew.claimable-classification :as claimable-classification]))

(def host-opts
  "Options PRF commands need from the Sew application.

   `:capabilities` declares `sew-v1`, so sew-gated CLI commands (benchmark
   validate, backstop, run-benchmark, ...) are accepted through this host.
   Bare `cli.dispatch/run` with no host options rejects them."
  {:capabilities #{"sew-v1"}
   :claimable-classification-fns {"sew-v1" claimable-classification/build-document}})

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
  "`clojure -M -m resolver-sim.protocols.sew.host run-scenario-only <scenario> ...`
   behaves like `resolver-sim.commands.scenario/-main` with Sew wired in; any
   other first argument is dispatched as a PRF CLI command."
  [& args]
  (if (= "run-scenario-only" (first args))
    (System/exit (:exit-code (run-scenario-main (rest args))))
    (System/exit (run-cli args))))
