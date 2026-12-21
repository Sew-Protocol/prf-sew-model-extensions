(ns resolver-sim.protocols.sew.force-authorisation-vocabulary
  "Sew-owned force-authorisation vocabulary.

   These values name Sew actions and Sew world-state regions. They were
   previously defined in the PRF composition namespace; PRF no longer carries
   Sew names, so the Sew model owns them here.")

(def force-authorisation-state-regions
  "Live Sew world-state region keys owned by the force-authorisation module.
   A world may carry these keys only when the active composition selects
   custody-execution-capability."
  #{:force-authorisations
    :force-authorisations/consumed
    :force-authorisations/consumption-records
    :next-force-authorisation-id})

(def force-authorisation-actions
  "Sew force-authorisation action-class vocabulary, used for admission gating.
   Values are the Sew action names dispatched by apply-action. Both British and
   American spellings are included because Sew registers both as distinct actions."
  #{"grant-force-authorisation"
    "grant-force-authorization"
    "grant-consensus-force-authorisation"
    "grant-related-claims-force-authorisation"
    "revoke-force-authorisation"
    "revoke-force-authorization"
    "execute-force-authorised-action"
    "execute-force-authorized-action"})

(def custody-execution-capability
  "Capability selector whose selection activates force-authorisation semantics."
  [:sew/force-authorisation :force-authorisation/custody-execution-v1])
