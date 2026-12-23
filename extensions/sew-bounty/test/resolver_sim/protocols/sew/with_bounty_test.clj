(ns resolver-sim.protocols.sew.with-bounty-test
  "Focused adapter regression tests for with-bounty idempot(ns resolver-sim.protocols.sew.with-bounty-test)ent replay."
  (:require [resolver-sim.protocols.sew.test-support.operation-resolution :as operation-resolution]
            [clojure.test :refer [deftest is]]
            [resolver-sim.protocols.sew.with-bounty-test-support :as proof]
            [resolver-sim.protocols.sew.with-bounty-test-fixtures :as fixtures]
            [resolver-sim.economics.with-bounty.verification :as verification]
            [resolver-sim.protocols.sew.with-bounty :as sut]))

(defn- applied-plan []
  (:plan (proof/evaluate-bounty
          {:event/context {:review/finalised? true
                           :event/actor :researcher/alice}
           :base/result {:resolved-amount 10000}
           :adapter-support sut/adapter-support})))

(defn- drift-violation [plan world]
  (try
    (sut/apply-with-bounty-plan plan world fixtures/funding-trust-policy)
    nil
    (catch clojure.lang.ExceptionInfo e
      (:violation/id (ex-data e)))))

(defn- plan-for-operation [root]
  (:plan (proof/evaluate-bounty
          {:event/context {:review/finalised? true
                           :event/actor :researcher/alice}
           :base/result-root root
           :base/result {:resolved-amount 10000}
           :adapter-support sut/adapter-support})))

(defn- base-world
  "Plain bounty world carrying only Sew's rooted operation resolution."
  []
  (select-keys (operation-resolution/empty-world) [:operation-resolution]))

(deftest idempotent-replay-rejects-fabricated-or-mutated-artifacts
  (let [plan (applied-plan)
        first-application (sut/apply-with-bounty-plan plan (base-world) fixtures/funding-trust-policy)
        world (:world first-application)
        payable-id (:plan/obligation-id plan)
        backing-id (str "backing-" payable-id)]
    (is (:idempotent? (sut/apply-with-bounty-plan plan world fixtures/funding-trust-policy)))
    (is (:valid? (verification/verify-application-world
                  world {:funding-trust-policy fixtures/funding-trust-policy})))
    (is (= :violation/with-bounty-state-drift
           (drift-violation plan
                            (assoc-in world [:with-bounty/payables payable-id
                                             :payable/amount] 1))))
    (is (= :violation/with-bounty-state-drift
           (drift-violation plan
                            (assoc-in world [:with-bounty/backings backing-id
                                             :backing/distribution-root]
                                      "sha256:fabricated"))))
    (is (= :violation/with-bounty-state-drift
           (drift-violation plan
                            (assoc-in world [:held-artifacts "held-adjustment-0"
                                             :artifact/hash]
                                      "sha256:fabricated"))))))

(deftest declared-reserve-cannot-be-overcommitted-across-plans
  (let [first-plan (plan-for-operation "sha256:operation-1")
        second-plan (plan-for-operation "sha256:operation-2")
        third-plan (plan-for-operation "sha256:operation-3")
        first-world (:world (sut/apply-with-bounty-plan first-plan (base-world) fixtures/funding-trust-policy))
        world (:world (sut/apply-with-bounty-plan second-plan first-world fixtures/funding-trust-policy))]
    (is (= :violation/bounty-reserve-overcommitted
           (drift-violation third-plan world)))))

(deftest pseudonymous-researcher-can-receive-a-modelled-payable
  (let [evaluation (proof/evaluate-bounty
                    {:event/context {:review/finalised? true
                                     :event/actor :researcher/pseudonym-7}
                     :base/result {:resolved-amount 10000}
                     :adapter-support sut/adapter-support})
        world (:world (sut/apply-with-bounty-plan (:plan evaluation) (base-world) fixtures/funding-trust-policy))
        payable (first (vals (:with-bounty/payables world)))]
    (is (= :applied (:status evaluation)))
    (is (= "researcher/pseudonym-7" (:payable/beneficiary payable)))
    (is (:valid? (verification/verify-application-world
                  world {:funding-trust-policy fixtures/funding-trust-policy})))))
