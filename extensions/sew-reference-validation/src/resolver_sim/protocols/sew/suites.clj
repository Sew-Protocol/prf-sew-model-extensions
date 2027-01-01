(ns resolver-sim.protocols.sew.suites
  "Sew-owned scenario suite definitions. Pure data: callers compose these with
   PRF's generic registry explicitly (resolver-sim.scenario.suites/compose-suite-registry);
   nothing here registers itself globally."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [resolver-sim.benchmark.runner :as runner]
            [resolver-sim.scenario.suites :as prf-suites]))

(def suites
  "Suite keyword -> definition ({:paths [\"resource:...\"] :protocol-id ...})."
  (with-open [r (java.io.PushbackReader. (io/reader (io/resource "suites/sew-suites.edn")))]
    (edn/read r)))

(defn registry
  "Sew's explicit suite registry: PRF's generic suites composed with Sew's own.
   Throws on any key collision. Pass it to the two-argument lookups in
   resolver-sim.scenario.suites and to the benchmark runner as :suite/registry."
  []
  (prf-suites/compose-suite-registry suites))

(defn known-suite-keys
  "Sorted keys of the composed registry (generic + Sew)."
  []
  (vec (sort (keys (registry)))))

(defn adapter
  "PRF's default benchmark adapter carrying Sew's explicit suite registry."
  []
  (assoc runner/default-adapter :suite-registry (registry)))
