(ns resolver-sim.protocols.sew.live-registry
  "PRF live-registry adapter for Sew resolver stake state."
  (:require [resolver-sim.registry.live :as live]))

;; The generic PRF registry hub has no protocol-specific defaults. Loading this
;; adapter installs the Sew resolver-stake view over the Sew world projection.
(def registered-resolver-stakes
  (live/register-registry! :sew-resolver {:world-path [:resolver-stakes]}))
