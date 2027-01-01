(ns resolver-sim.protocols.sew.analysis-extension
  "Optional Sew trace, property-validation, and reporting integrations."
  (:require [resolver-sim.protocols.registry :as registry]
            [resolver-sim.protocols.sew.advisory :as advisory]
            [resolver-sim.protocols.sew.claimable-classification :as claimable-classification]
            [resolver-sim.protocols.sew.equilibrium :as equilibrium]
            [resolver-sim.protocols.sew.invariants :as invariants]
            [resolver-sim.protocols.sew.projection :as projection]
            [resolver-sim.protocols.sew.validator-registry :as validator-registry]
            [resolver-sim.yield.evidence :as yield-evidence]))

(defn- mechanism-projection
  "Sew's mechanism-summary projection for scenario extraction. `ctx` carries the
   replay, its trace and metrics, and PRF's `count-action` and `metric` helpers."
  [{:keys [replay trace metrics count-action metric]}]
  {"escrow" {"created" (count-action "create_escrow") "released" (count-action "release_escrow")
             "disputed" (count-action "raise_dispute")
             "finalized" (+ (count-action "release_escrow") (count-action "release_claimable")
                            (count-action "finalize_claimable"))}
   "dispute" {"raised" (count-action "raise_dispute") "resolved" (count-action "execute_resolution")
              "appealed" (count-action "escalate_dispute") "outcome" (:outcome replay)}
   "slashing" {"attempts" (count-action "propose_fraud_slash") "executed" (count-action "execute_fraud_slash")
               "unmet_obligations" (metric metrics "unrealized" 0)}
   "claimable" {"total_claimable" (metric metrics "claimable" 0) "stale_claimables" 0}
   "temporal" {"steps" (count trace) "clock_mode" "discrete-step"
               "consistent" (every? #(or (:time %) (:block-time %)) trace)}})

(defn register-capabilities! []
  (registry/register-capability!
   "sew-v1" :analysis/advisory
   {:suggest-actions advisory/suggest-actions
    :session-signals advisory/session-signals
    :evaluate-payoff advisory/evaluate-payoff
    :evaluate-attack-objective advisory/evaluate-attack-objective})
  (registry/register-capability! "sew-v1" :analysis/trace-projection projection/trace-end-projection)
  (registry/register-capability! "sew-v1" :analysis/scenario-extraction
                                 {:replay-metrics-observed? true
                                  :mechanism-projection mechanism-projection
                                  :claimable-classification claimable-classification/build-document})
  (registry/register-capability! "sew-v1" :analysis/post-replay-invariants invariants/check-all)
  (registry/register-capability! "sew-v1" :analysis/yield-evidence yield-evidence/get-evidence)
  (registry/register-capability! "sew-v1" :analysis/funds-ledger-view projection/funds-ledger-view)
  (registry/register-capability! "sew-v1" :analysis/accounting-projection projection/accounting-projection-v1)
  (registry/register-capability! "sew-v1" :analysis/mechanism-property-validators
                                 equilibrium/mechanism-property-validators)
  (registry/register-capability! "sew-v1" :analysis/equilibrium-concept-validators
                                 equilibrium/equilibrium-concept-validators)
  (registry/register-capability! "sew-v1" :analysis/validator-descriptors
                                 validator-registry/validator-descriptors))

(registry/register-capability-provider! "sew-v1" :analysis register-capabilities!)
(register-capabilities!)

(def installed? true)
