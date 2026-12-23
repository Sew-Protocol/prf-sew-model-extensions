(ns resolver-sim.protocols.sew.replay-support
  "Replay helpers for Sew tests that run through the runner capability with
   Sew's operation capability explicitly selected."
  (:require [resolver-sim.protocols.sew :as sew]
            [resolver-sim.protocols.sew.operation-selection :as operation-selection]
            ;; Registers the :runner/replay capability used by sew/replay-with-sew-protocol.
            [resolver-sim.protocols.sew.reference-validation-extension]))

(defn selected
  "Scenario with Sew's operation capability selected."
  [scenario]
  (operation-selection/selected-scenario scenario))

(defn replay-selected
  "sew/replay-with-sew-protocol over a scenario with the operation capability selected."
  ([scenario] (replay-selected scenario {}))
  ([scenario opts] (sew/replay-with-sew-protocol (selected scenario) opts)))
