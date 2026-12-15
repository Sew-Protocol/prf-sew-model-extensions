(ns resolver-sim.protocols.sew.semantic-contract
  "Sew-owned semantic declarations consumed through rooted PRF capability
   resolution. This is the source of Sew operation classes, action identities,
   live state regions, and invariant identities."
  )

(def custody-execution-capability-key
  [:sew/force-authorisation :force-authorisation/custody-execution-v1])

(def force-authorisation-operation-classes
  {:sew/escrow-principal-deposited :ordinary
   :sew/appeal-bond-posted :ordinary
   :sew/resolver-yield-accrued :ordinary
   :sew/deferred-yield-reserved :ordinary
   :sew/yield-accrued :ordinary
   :sew/bounty-custody-reserve :ordinary
   :sew/bounty-direct-payout :ordinary
   :sew/pro-rata-held-credit :ordinary
   :sew/ordinary-release :ordinary
   :sew/ordinary-refund :ordinary
   :sew/ordinary-settlement :ordinary})

(def force-authorisation-actions
  #{"grant-force-authorisation"
    "grant-force-authorization"
    "grant-consensus-force-authorisation"
    "grant-related-claims-force-authorisation"
    "revoke-force-authorisation"
    "revoke-force-authorization"
    "execute-force-authorised-action"
    "execute-force-authorized-action"})

(def force-authorisation-state-regions
  #{:force-authorisations
    :force-authorisations/consumed
    :force-authorisations/consumption-records
    :next-force-authorisation-id})

(def force-authorisation-invariant-modules
  #{[:sew/force-authorisation :lifecycle-consistent]
    [:sew/force-authorisation :governance-origin]})

(def force-authorisation-policy-schema-refs
  {:force-authorisation :sew/force-authorisation-governed-provenance.v1})

(def semantic-composition-modules
  {:actions force-authorisation-actions
   :state-regions force-authorisation-state-regions
   :invariants force-authorisation-invariant-modules})

(defn semantic-operation-class
  "Sew's operation class table for manifest entrypoint consumers. The same
   table is declared in the capability descriptor and committed by PRF's
   extension resolution."
  [operation-id]
  (get force-authorisation-operation-classes operation-id :never-overrideable))
