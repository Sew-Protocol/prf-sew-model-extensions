(ns resolver-sim.protocols.sew.extension
  "Registers the Sew model adapter with PRF's generic protocol registry."
  (:require [resolver-sim.protocols.registry :as registry]))

(registry/register-extension! "sew-v1" 'resolver-sim.protocols.sew/protocol)
