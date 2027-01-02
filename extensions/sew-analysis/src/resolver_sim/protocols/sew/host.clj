(ns resolver-sim.protocols.sew.host
  "Sew's explicit application wiring for PRF. PRF takes these values as host
   options (`:capabilities`, `:claimable-classification-fns`, ...); it never
   looks them up by name, from a registry, or from the classpath. Sew entry
   points pass `host-opts` when they call PRF commands."
  (:require [resolver-sim.benchmark.cli :as benchmark-cli]
            [resolver-sim.cli.dispatch :as dispatch]
            [resolver-sim.commands.scenario :as scenario]
            [resolver-sim.io.resource-path :as rp]
            [resolver-sim.protocols.registry :as preg]
            [resolver-sim.protocols.sew.claimable-classification :as claimable-classification]
            [resolver-sim.protocols.sew.operation-selection :as operation-selection]
            [resolver-sim.protocols.sew.procedure-evidence :as procedure-evidence]
            [resolver-sim.protocols.sew.types :as types]
            [resolver-sim.protocols.sew.suites :as sew-suites]))

(def protocol-id
  "The Sew protocol adapter id."
  "sew-v1")

(def host-opts
  "Options PRF commands need from the Sew application.

   `:capabilities` declares `sew-v1`, so sew-gated CLI commands (benchmark
   validate, backstop, run-benchmark, ...) are accepted through this host.
   Bare `cli.dispatch/run` with no host options rejects them.

   `:suite-registry` is Sew's explicit suite registry (PRF generic suites
   composed with Sew's own). run-benchmark resolves Sew pack benchmarks'
   suite references through it, and its zero-scenario guard honours it."
  {:capabilities #{protocol-id}
   :claimable-classification-fns {protocol-id claimable-classification/build-document}
   ;; Trust-sequence definitions name the application protocol as
   ;; :protocol/sew; benchmark scenarios use the adapter id "sew-v1".
   :evidence-adapters {:protocol/sew procedure-evidence/sew-evidence-adapter
                       protocol-id procedure-evidence/sew-evidence-adapter}
   :suite-registry (sew-suites/registry)})

(defn- with-selected-operation-resolution [f]
  (let [original-empty-world types/empty-world]
    (with-redefs [types/empty-world
                  (fn
                    ([] (assoc (original-empty-world)
                               :operation-resolution operation-selection/operation-resolution))
                    ([initial-time]
                     (assoc (original-empty-world initial-time)
                            :operation-resolution operation-selection/operation-resolution)))]
      (f))))

(def sew-pack-registry-path
  "Sew's benchmark pack registry. It ships as a classpath resource in
   sew-protocol-model; the manifests it names resolve relative to it."
  "resource:benchmarks/packs/sew/registry.edn")

(defn- sew-benchmark-entry
  "One PRF benchmark index entry for a Sew pack registry item. Ids are
   `<pack>/<benchmark-name>`, e.g. `sew/force-authorisation-custody-v1`."
  [pack-name {:keys [benchmark/id benchmark/file benchmark/status]}]
  (let [manifest-path (rp/relative-to sew-pack-registry-path file)
        manifest (rp/edn-read manifest-path)]
    {:id (str pack-name "/" (name id))
     :benchmark/id id
     :description (or (:benchmark/description manifest) (name id))
     :status status
     :claims (count (:benchmark/claims manifest))
     :coverage-status (:benchmark/coverage-status manifest)
     :manifest manifest-path}))

(defn sew-benchmark-index
  "Sew's benchmark index in the shape `resolver-sim.benchmark.cli/*benchmark-index*`
   expects: {:benchmarks [{:id :benchmark/id :manifest ...} ...]}. Built from
   Sew's own pack registry; PRF's default index is merged in by PRF."
  []
  (let [registry (rp/edn-read sew-pack-registry-path)
        pack-name (name (:pack/id registry))]
    {:benchmarks (mapv #(sew-benchmark-entry pack-name %) (:benchmarks registry))}))

(defn with-benchmark-index
  "Run `f` with Sew's benchmark index bound for PRF's benchmark CLI. The
   binding is thread-local and scoped to this call; PRF merges it over its
   default index. Anything `f` spawns on another thread needs `bound-fn`."
  [f]
  (binding [benchmark-cli/*benchmark-index* (sew-benchmark-index)]
    (f)))

(defn- with-default-protocol
  "Run `f` with Sew as the protocol for scenarios that do not name one.

   Scenario files without a `:protocol` key (for example
   S-DR-084-evidence-after-settlement-rejected.edn) are Sew scenarios. PRF's
   default registry is generic-only, so its single-scenario execution would
   otherwise resolve a nil protocol and fail. The default is set only for the
   duration of a Sew host entry call; scenario files, their input hashes and
   any scenario that names a protocol are unaffected."
  [f]
  (with-redefs [preg/default-protocol-id protocol-id]
    (f)))

(defn run-cli
  "Dispatch PRF CLI `args` with Sew's host options and Sew's benchmark index
   bound. Returns an exit code."
  [args]
  (with-selected-operation-resolution
   #(with-default-protocol
      (fn [] (with-benchmark-index (fn [] (dispatch/run (vec args) host-opts)))))))

(defn run-scenario-main
  "Run the single-scenario command with Sew's host options; prints the result
   and returns it."
  [args]
  (with-selected-operation-resolution
   #(with-default-protocol (fn [] (scenario/run-main! (vec args) host-opts)))))

(defn -main
  "`clojure -M -m resolver-sim.protocols.sew.host run-scenario-only <scenario> ...`
   behaves like `resolver-sim.commands.scenario/-main` with Sew wired in; any
   other first argument is dispatched as a PRF CLI command."
  [& args]
  (if (= "run-scenario-only" (first args))
    (System/exit (:exit-code (run-scenario-main (rest args))))
    (System/exit (run-cli args))))
