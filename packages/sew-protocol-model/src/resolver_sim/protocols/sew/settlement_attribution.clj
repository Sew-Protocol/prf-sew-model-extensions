(ns resolver-sim.protocols.sew.settlement-attribution
  "Sew settlement identity and held-adjustment attribution commitments."
  (:require [resolver-sim.hash.canonical :as hash]))

(defn- exact-amount
  [field value]
  (if (integer? value)
    value
    (throw (ex-info "settlement amount must be an exact integer"
                    {:type :invalid-settlement-amount :field field :value value}))))

(defn settlement-identity
  "Canonical identity binding a settlement to its custody adjustments."
  [{:keys [workflow-id token direction filled recipient]}]
  (hash/hash-with-intent {:hash/intent :projection-artifact}
                         {:kind :sew/settlement
                          :workflow-id workflow-id
                          :token token
                          :direction direction
                          :filled (exact-amount :filled filled)
                          :recipient recipient}))

(defn settlement-held-adjustment-set-root
  "Content-addressed root over a settlement's attributed adjustments."
  [adjustments]
  (hash/hash-with-intent {:hash/intent :projection-artifact}
                         {:kind :sew/settlement-attribution
                          :adjustments
                          (mapv (fn [adjustment]
                                  {:id (:held-adjustment/id adjustment)
                                   :amount (exact-amount :amount (:amount adjustment))
                                   :direction (:held/direction adjustment)})
                                (sort-by :held-adjustment/id adjustments))}))
