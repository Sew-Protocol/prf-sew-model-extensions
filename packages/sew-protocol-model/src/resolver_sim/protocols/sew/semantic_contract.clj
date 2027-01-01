(ns resolver-sim.protocols.sew.semantic-contract
  "Sew-owned semantic declarations consumed through rooted PRF capability
   resolution. This is the source of Sew operation classes, action identities,
   live state regions, and invariant identities."
  (:require [resolver-sim.protocols.sew.force-authorisation-vocabulary :as fa-vocab]))

;; The force-authorisation names are defined once, in the vocabulary namespace.
(def custody-execution-capability-key fa-vocab/custody-execution-capability)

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

(def force-authorisation-actions fa-vocab/force-authorisation-actions)

(def force-authorisation-state-regions fa-vocab/force-authorisation-state-regions)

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
