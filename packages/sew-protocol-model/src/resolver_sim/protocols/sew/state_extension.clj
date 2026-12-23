(ns resolver-sim.protocols.sew.state-extension
  "Sew-owned state descriptors registered with PRF's generic inspection API."
  (:require [resolver-sim.state]))

(def ^:private custody-paths
  [[:held-adjustments] [:held-ledger/index] [:total-held]
   [:held/positions] [:held-artifacts]])

(defn- register-model! [descriptor recognizer]
  ;; Older pinned PRF cores carry static descriptors. Newer cores expose this
  ;; extension hook, so the Sew package owns its descriptors there.
  (when-let [register (ns-resolve 'resolver-sim.state 'register-state-model!)]
    (register descriptor {:recognizer recognizer})))

(register-model!
 {:state/model-id :sew/runtime
  :state/label "Sew runtime world"
  :state/class :protocol-world
  :state/authority :operational
  :representation/completeness :complete
  :representation/purposes #{:runtime :checkpoint :counterfactual :generation}
  :state/owner :sew
  :state/regions
  [{:region/id :temporal :paths [[:block-time] [:context/time]]
    :region/authority :temporal}
   {:region/id :custody :paths custody-paths
    :region/authority :materialized
    :region/path-authority {[:held-adjustments] :canonical
                            [:held-ledger/index] :materialized
                            [:total-held] :materialized
                            [:held/positions] :materialized
                            [:held-artifacts] :materialized}}
   {:region/id :escrow :paths [[:escrow-transfers] [:escrow-settings]
                               [:pending-settlements] [:dispute-levels]]
    :region/authority :operational}
   {:region/id :claims :paths [[:claimable] [:claimable-v2]]
    :region/authority :operational}
   {:region/id :fees :paths [[:total-fees] [:total-fees-withdrawn]
                             [:fee-payouts] [:fee-recipients]]
    :region/authority :operational}
   {:region/id :derived-state :paths [[:live-states]]
    :region/authority :diagnostic}
   {:region/id :authority :paths [[:force-authorisations] [:resolver-stakes]
                                  [:pending-fraud-slashes]]
    :region/authority :operational}]
  :state/relationships
  [{:relationship/id :sew/held-ledger-materialization
    :relationship/type :materialized-from
    :source {:path [:held-adjustments] :authority :canonical}
    :targets (mapv (fn [path] {:path path :authority :materialized})
                   (rest custody-paths))
    :verification :state/held-custody-reconciliation}
   {:relationship/id :sew/terminal-custody-snapshot
    :relationship/type :projection-of
    :target-model :sew/terminal-custody-snapshot}]}
 (fn [value] (and (map? value) (contains? value :escrow-transfers))))

(register-model!
 {:state/model-id :sew/financial-lifecycle
  :state/label "Sew financial-health lifecycle"
  :state/class :state-machine
  :state/authority :derived-operational
  :representation/completeness :complete
  :representation/purposes #{:runtime :lifecycle}
  :state/owner :sew-financial-lifecycle
  :state/regions [{:region/id :episode
                   :paths [[:lifecycle/state] [:episode/events] [:episode/id]]
                   :region/authority :derived}]}
 (fn [value]
   (and (map? value) (contains? value :lifecycle/state)
        (contains? value :episode/events))))

(register-model!
 {:state/model-id :sew/terminal-custody-snapshot
  :state/label "Sew terminal custody snapshot"
  :state/class :projection
  :state/authority :derived
  :representation/completeness :projection
  :representation/purposes #{:terminal-commitment}
  :state/owner :sew-terminal-state-snapshot}
 (fn [value]
   (and (map? value) (= :sew-terminal-state-snapshot (:artifact/type value)))))

(register-model!
 {:state/model-id :sew/evm-comparison
  :state/label "Sew EVM-comparable projection"
  :state/class :projection
  :state/authority :derived
  :representation/completeness :projection
  :representation/purposes #{:cross-implementation-comparison}
  :state/owner :sew-diff}
 nil)
