(ns resolver-sim.protocols.sew.suites
  "Sew-owned scenario suite definitions. Pure data: callers compose these with
   PRF's generic registry explicitly (resolver-sim.scenario.suites/compose-suite-registry);
   nothing here registers itself globally."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]))

(def suites
  "Suite keyword -> definition ({:paths [\"resource:...\"] :protocol-id ...})."
  (with-open [r (java.io.PushbackReader. (io/reader (io/resource "suites/sew-suites.edn")))]
    (edn/read r)))
