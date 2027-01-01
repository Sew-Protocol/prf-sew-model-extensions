(ns resolver-sim.protocols.sew.procedure-evidence
  "Sew's host supplied procedure evidence vocabulary for PRF witnesses.")

(def sew-evidence-adapter
  {:step-evidence-types
   {:prf.step/authorisation-granted "force-authorisation-granted"
    :prf.step/authorised-execution "force-authorisation-executed"
    :prf.step/authorised-consumption-custody-adjustment "escrow-released"}
   :correlation-paths
   {"force-authorisation-granted" [[:inputs :force-auth/auth-id]
                                   [:inputs :force-auth/after :created-auth-id]]
    "force-authorisation-executed" [[:inputs :force-auth/auth-id]
                                    [:inputs :force-auth/after :auth-id]]
    "escrow-released" [[:inputs :force-auth/auth-id]
                       [:inputs :finalize/authorization-id]]}})
