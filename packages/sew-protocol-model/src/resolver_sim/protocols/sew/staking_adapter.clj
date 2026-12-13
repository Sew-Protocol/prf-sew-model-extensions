(ns resolver-sim.protocols.sew.staking-adapter
  "Sew's thin adapter over the PRF application staking kernel.

   This first integration keeps Sew's existing world balance and evidence
   projections while deriving stake lifecycle state through the shared kernel.
   The modeled custody roots are simulation evidence; they are not claims about
   on-chain custody or independent authentication."
  (:require [resolver-sim.economics.staking :as staking]
            [resolver-sim.hash.canonical :as canonical]
            [resolver-sim.hash.reference :as ref]))

(def ^:private application-root
  (ref/sha256-ref
   (canonical/domain-hash "PRF_SEW_RESOLVER_STAKING_APPLICATION_V1"
                          {:application :sew/resolver-staking
                           :profile/version 1})))

(def ^:private authority-root
  (ref/sha256-ref
   (canonical/domain-hash "PRF_SEW_RESOLVER_STAKING_AUTHORITY_V1"
                          {:authority :sew/model-admission
                           :application/root application-root
                           :profile/version 1})))

(defn- rooted [domain value]
  (ref/sha256-ref (canonical/domain-hash domain value)))

(defn- principal [resolver]
  {:principal/kind :opaque-id :principal/ref (str resolver)})

(defn- policy []
  (let [built (staking/build-policy
               {:application-root application-root
                :id :sew-resolver-stake-v1
                :asset :USDC
                :authority-root authority-root
                :withdrawal-beneficiary {:principal/kind :opaque-id
                                         :principal/ref "sew-resolver-stake-owner"}
                :slash-destination :sew/slash-distribution
                :slash-source :restricted-then-available
                :outcome-dispositions {:sew/responsibility-complete :release
                                       :sew/authorized-slash :slash
                                       :sew/dispute-timeout :slash}})]
    (when-not (:accepted? built)
      (throw (ex-info "Invalid Sew staking policy" {:errors (:errors built)})))
    (:policy built)))

(defn- proof-root [resolver amount operation-id]
  (rooted "PRF_SEW_MODELED_STAKE_CUSTODY_V1"
          {:resolver (str resolver) :amount amount :operation/id operation-id}))

(defn- position-id [resolver generation]
  (str "sew-resolver:" resolver ":" generation))

(defn- next-operation-id [position resolver action]
  (str "sew-stake:" resolver ":" action ":"
       (count (:position/operations position))))

(defn- custody [resolver generation amount operation-id]
  (let [stake-policy (policy)]
    {:custody/basis :modeled
     :application/root application-root
     :position/id (position-id resolver generation)
     :policy/root (:policy/root stake-policy)
     :custody/asset :USDC
     :custody/position-ref (str "sew-resolver-stake:" resolver)
     :custody/amount amount
     :custody/proof-root (proof-root resolver amount operation-id)}))

(defn- post-position [resolver generation amount]
  (let [op-position-id (position-id resolver generation)
        operation-id (str "sew-stake:" op-position-id ":post:0")
        result (staking/post
                {:position/id op-position-id
                 :application/root application-root
                 :principal (principal resolver)
                 :funder (principal resolver)
                 :asset :USDC
                 :amount amount
                 :policy (policy)
                 :operation/id operation-id
                 :custody (custody resolver generation amount operation-id)})]
    (if (:accepted? result)
      (:position result)
      (throw (ex-info "Sew stake post rejected by shared kernel"
                      {:resolver resolver :errors (:errors result)})))))

(defn- position-from-world [world resolver]
  (let [existing (get-in world [:sew/staking-positions resolver])]
    (or (when (= :active (:position/status existing)) existing)
      (when-not existing
       (let [amount (get-in world [:resolver-stakes resolver] 0)]
        (when (pos? amount)
          (when-not (integer? amount)
            (throw (ex-info "Sew stake amount is not an integer kernel unit"
                            {:resolver resolver :amount amount})))
          (post-position resolver (get-in world [:sew/staking-generation resolver] 0)
                         amount)))))))

(defn register
  "Apply a Sew resolver stake deposit with the shared staking kernel.
   Existing legacy stake is deterministically bootstrapped on first use."
  [world resolver amount]
  (when-not (and (integer? amount) (pos? amount))
    (throw (ex-info "Sew stake must use positive integer asset units"
                    {:resolver resolver :amount amount})))
  (let [stored-position (get-in world [:sew/staking-positions resolver])
        closed? (= :closed (:position/status stored-position))
        generation (if closed?
                     (inc (get-in world [:sew/staking-generation resolver] 0))
                     (get-in world [:sew/staking-generation resolver] 0))
        position (when-not closed? (position-from-world world resolver))
        operation-id (next-operation-id position resolver "fund")
        result (if position
                 (staking/fund position
                               {:amount amount :funder (principal resolver)
                                :operation/id operation-id
                                :custody (custody resolver generation amount operation-id)})
                 {:accepted? true :position (post-position resolver generation amount)})]
    (if (:accepted? result)
      (cond-> (assoc-in world [:sew/staking-positions resolver] (:position result))
        true (assoc-in [:sew/staking-generation resolver] generation)
        closed? (update-in [:sew/staking-position-history resolver] (fnil conj [])
                           stored-position))
      (throw (ex-info "Sew stake deposit rejected by shared kernel"
                      {:resolver resolver :errors (:errors result)})))))

(defn withdraw
  "Apply a Sew resolver stake withdrawal with the shared staking kernel."
  [world resolver amount]
  (let [position (position-from-world world resolver)
        operation-id (next-operation-id position resolver "withdraw")
        result (when position
                 (staking/withdraw position {:amount amount :operation/id operation-id}))]
    (if (:accepted? result)
      {:accepted? true :position (:position result)}
      {:accepted? false
       :errors (or (:errors result) [:stake-position-not-found])})))

(defn slash
  "Apply a Sew-authorized slash to an application position.

   Sew determines the penalty and authority before calling this function. The
   generated roots bind that admitted model decision into the shared kernel;
   they do not authenticate an external governance or adjudication record."
  [world resolver amount outcome-kind]
  (let [position (position-from-world world resolver)]
    (if-not (and position (integer? amount) (pos? amount))
      {:accepted? false :errors [:invalid-sew-slash-input]}
      (let [restriction-id (str "sew-slash:" resolver ":"
                                (count (:position/operations position)))
            responsibility-root
            (rooted "PRF_SEW_RESOLVER_STAKING_RESPONSIBILITY_V1"
                    {:application/root application-root
                     :resolver (str resolver)
                     :responsibility :sew/authorized-slash
                     :restriction/id restriction-id})
            responsibility {:responsibility/root responsibility-root}
            admission-root
            (rooted "PRF_SEW_RESOLVER_STAKING_ADMISSION_V1"
                    {:position/root (:position/root position)
                     :responsibility/root responsibility-root
                     :restriction/id restriction-id
                     :amount amount
                     :authority/root authority-root})
            admission {:responsibility/admission-status :admitted
                       :responsibility/admission-root admission-root
                       :application/root application-root
                       :position/id (:position/id position)
                       :policy/root (:policy/root position)
                       :responsibility/root responsibility-root
                       :restriction/amount amount
                       :principal/ref (:principal/ref (:principal position))
                       :authority/root authority-root}
            restrict-id (next-operation-id position resolver "slash-restrict")
            restricted (staking/restrict
                        position
                        {:restriction/id restriction-id
                         :responsibility responsibility
                         :amount amount
                         :admission admission
                         :operation/id restrict-id})]
        (if-not (:accepted? restricted)
          {:accepted? false :errors (:errors restricted)}
          (let [position' (:position restricted)
                settle-id (next-operation-id position' resolver "slash-settle")
                outcome-root
                (rooted "PRF_SEW_RESOLVER_STAKING_OUTCOME_V1"
                        {:position/root (:position/root position')
                         :restriction/id restriction-id
                         :outcome/kind outcome-kind
                         :slash-amount amount
                         :admission/root admission-root
                         :authority/root authority-root})
                settled (staking/settle-restriction
                         position'
                         {:restriction/id restriction-id
                          :operation/id settle-id
                          :outcome {:application/root application-root
                                    :position/id (:position/id position')
                                    :policy/root (:policy/root position')
                                    :restriction/id restriction-id
                                    :responsibility/root responsibility-root
                                    :outcome/kind outcome-kind
                                    :outcome/root outcome-root
                                    :outcome/admission-status :admitted
                                    :outcome/authority-root authority-root
                                    :outcome/admission-root admission-root
                                    :outcome/slash-amount amount}})]
            (if (:accepted? settled)
              {:accepted? true :position (:position settled)}
              {:accepted? false :errors (:errors settled)})))))))

(defn lock-assignment
  "Restrict the configured Sew minimum stake for a resolver's dispute
   assignment. `amount` is Sew profile policy, not a kernel decision."
  [world resolver workflow-id amount]
  (cond
    (not (and (integer? amount) (pos? amount)))
    {:accepted? false :errors [:invalid-assignment-lock-amount]}

    (get-in world [:sew/staking-locks workflow-id])
    {:accepted? false :errors [:assignment-stake-already-locked]}

    :else
    (let [position (position-from-world world resolver)]
      (if-not position
        {:accepted? false :errors [:resolver-position-not-found]}
        (let [restriction-id (str "sew-assignment:" workflow-id ":" resolver)
              responsibility-root
              (rooted "PRF_SEW_DISPUTE_ASSIGNMENT_V1"
                      {:application/root application-root
                       :workflow/id workflow-id
                       :resolver (str resolver)
                       :purpose :sew/dispute-resolution})
              admission-root
              (rooted "PRF_SEW_DISPUTE_ASSIGNMENT_ADMISSION_V1"
                      {:position/root (:position/root position)
                       :workflow/id workflow-id
                       :resolver (str resolver)
                       :restriction/id restriction-id
                       :amount amount
                       :authority/root authority-root})
              responsibility {:responsibility/root responsibility-root}
              admission {:responsibility/admission-status :admitted
                         :responsibility/admission-root admission-root
                         :application/root application-root
                         :position/id (:position/id position)
                         :policy/root (:policy/root position)
                         :responsibility/root responsibility-root
                         :restriction/amount amount
                         :principal/ref (:principal/ref (:principal position))
                         :authority/root authority-root}
              operation-id (next-operation-id position resolver "assignment-lock")
              result (staking/restrict
                      position
                      {:restriction/id restriction-id
                       :responsibility responsibility
                       :amount amount
                       :admission admission
                       :operation/id operation-id})]
          (if (:accepted? result)
            {:accepted? true
             :lock {:workflow/id workflow-id
                    :resolver resolver
                    :restriction/id restriction-id
                    :responsibility/root responsibility-root
                    :admission/root admission-root
                    :amount amount}
             :world (-> world
                        (assoc-in [:sew/staking-positions resolver] (:position result))
                        (assoc-in [:sew/staking-locks workflow-id]
                                  {:resolver resolver
                                   :restriction/id restriction-id
                                   :responsibility/root responsibility-root
                                   :admission/root admission-root
                                   :amount amount}))}
            {:accepted? false :errors (:errors result)}))))))

(defn release-assignment
  "Release a workflow-scoped assignment lock after finalization or escalation."
  [world workflow-id]
  (if-let [lock (get-in world [:sew/staking-locks workflow-id])]
    (let [resolver (:resolver lock)
          restriction-id (:restriction/id lock)
          responsibility-root (:responsibility/root lock)
          admission-root (:admission/root lock)
          position (get-in world [:sew/staking-positions resolver])]
      (if-not position
        {:accepted? false :errors [:resolver-position-not-found]}
        (let [operation-id (next-operation-id position resolver "assignment-release")
              outcome-root
              (rooted "PRF_SEW_DISPUTE_ASSIGNMENT_RELEASE_V1"
                      {:position/root (:position/root position)
                       :workflow/id workflow-id
                       :resolver (str resolver)
                       :restriction/id restriction-id
                       :responsibility/root responsibility-root
                       :admission/root admission-root})
              result (staking/settle-restriction
                      position
                      {:restriction/id restriction-id
                       :operation/id operation-id
                       :outcome {:application/root application-root
                                 :position/id (:position/id position)
                                 :policy/root (:policy/root position)
                                 :restriction/id restriction-id
                                 :responsibility/root responsibility-root
                                 :outcome/kind :sew/responsibility-complete
                                 :outcome/root outcome-root
                                 :outcome/admission-status :admitted
                                 :outcome/authority-root authority-root
                                 :outcome/admission-root admission-root
                                 :outcome/slash-amount 0}})]
          (if (:accepted? result)
            {:accepted? true
             :world (-> world
                        (assoc-in [:sew/staking-positions resolver] (:position result))
                        (update :sew/staking-locks dissoc workflow-id)
                        (update-in [:sew/staking-lock-history workflow-id] (fnil conj [])
                                   {:resolver resolver
                                    :restriction/id restriction-id
                                    :outcome/root outcome-root
                                    :status :released}))}
            {:accepted? false :errors (:errors result)}))))
    {:accepted? true :world world :no-op? true}))

(defn reassign
  "Atomically derive a pure-world release of the old assignment lock and
   restriction for the newly selected resolver. The caller publishes this
   world only if both kernel transitions are accepted."
  [world workflow-id resolver amount]
  (let [released (release-assignment world workflow-id)]
    (if-not (:accepted? released)
      released
      (let [locked (if (and (integer? amount) (pos? amount))
                     (lock-assignment (:world released) resolver workflow-id amount)
                     {:accepted? true :world (:world released)})]
        locked))))

(defn position [world resolver]
  (position-from-world world resolver))
