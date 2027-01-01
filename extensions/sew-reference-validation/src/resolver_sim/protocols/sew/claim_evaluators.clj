(ns resolver-sim.protocols.sew.claim-evaluators
  "Sew-owned benchmark claim evaluators for the reversal-slashing pack.
   PRF no longer registers these claims; the application passes `evaluators`
   explicitly to PRF (resolver-sim.benchmark.claims/evaluate-manifest-claims
   `{:evaluators ...}` or run-benchmark `:benchmark/claim-evaluators`). Nothing
   here registers itself globally."
  (:require [clojure.string :as str]))

(def reversal-claim-coverage
  "Claim id -> scenario ids that must each replay, pass expectations and keep accounting invariants."
  {:claim/reversal-reviewer-due-process
   ["DR-N-001-reversal-slash-appeal-lifecycle"
    "DR-N-002-reversal-slash-appeal-rejected"
    "DR-N-003-reversal-slash-appeal-window-expired"
    "DR-N-004-reversal-slash-appeal-wrong-party"]
   :claim/reversal-slash-conservation
   ["DR-N-001-reversal-slash-appeal-lifecycle"
    "DR-R-001-reversal-slash-insufficient-stake"]
   :claim/vindication-stability
   ["DR-N-001-reversal-slash-appeal-lifecycle"
    "DR-O-001-vindication-4-level"
    "DR-O-002-vindication-minimum-stake"
    "DR-O-003-vindication-zero-stake"]
   :claim/challenge-bounty-correctness
   ["DR-Q-001-challenge-bounty-reversal"
    "DR-Q-002-challenge-bounty-no-challenger"]
   :claim/governance-force-reversal-authorized
   ["DR-P-001-force-reversal-slash"
    "DR-P-002-force-reversal-slash-idempotent"]})

(def reversal-claim-invariants
  "Claim id -> invariant ids every required scenario must report as :pass."
  {:claim/reversal-reviewer-due-process
   [:slash-distribution-consistent :resolver/balances-conserved :conservation-of-funds]
   :claim/reversal-slash-conservation
   [:slash-distribution-consistent :conservation-of-funds]
   :claim/vindication-stability
   [:slash-distribution-consistent :resolver/balances-conserved :conservation-of-funds]
   :claim/challenge-bounty-correctness
   [:slash-distribution-consistent :resolver/balances-conserved :conservation-of-funds]
   :claim/governance-force-reversal-authorized
   [:slash-distribution-consistent :resolver/balances-conserved :conservation-of-funds]})

(defn- expectation-passed?
  [result]
  (true? (get-in result [:checks :expectations :ok?])))

(defn- reversal-claim-check
  "Verify that every scenario specifically registered for a reversal claim ran,
   passed its replay and declared expectations, and produced passing accounting
   invariants. Returns reviewer-readable assertions for each required scenario."
  [claim-id results]
  (let [required-scenarios (get reversal-claim-coverage claim-id)
        required-invariants (get reversal-claim-invariants claim-id)
        by-id (group-by (comp str/upper-case :scenario/id) results)
        assertions
        (mapv (fn [scenario-id]
                (let [result (first (get by-id (str/upper-case scenario-id)))
                      invariant-results (:invariant-results result)
                      missing-invariants (->> required-invariants
                                              (remove (fn [id]
                                                        (some #(= id (:id %)) invariant-results)))
                                              vec)
                      failed-invariants (->> required-invariants
                                             (keep (fn [id]
                                                     (let [entry (some #(when (= id (:id %)) %) invariant-results)]
                                                       (when (and entry (not= :pass (:result entry))) id))))
                                             vec)]
                  {:scenario/id scenario-id
                   :scenario/present? (boolean result)
                   :replay/outcome (:outcome result)
                   :expectations/passed? (when result (expectation-passed? result))
                   :invariants/missing missing-invariants
                   :invariants/failed failed-invariants
                   :holds? (and result
                                (= :pass (:outcome result))
                                (expectation-passed? result)
                                (empty? missing-invariants)
                                (empty? failed-invariants))}))
              required-scenarios)
        violations (->> assertions
                        (keep (fn [assertion]
                                (when-not (:holds? assertion)
                                  {:type :reversal-claim-scenario-failed
                                   :scenario/id (:scenario/id assertion)
                                   :message "Required reversal-claim scenario did not satisfy replay, expectation, and invariant checks"
                                   :details (dissoc assertion :holds?)})))
                        vec)]
    (if (empty? results)
      {:outcome :not-exercised
       :violations [{:type :missing-reversal-claim-results
                     :message "No scenario results were supplied for reversal claim evaluation"}]
       :assertions []}
      {:holds? (empty? violations)
       :violations violations
       :assertions assertions})))

(def appeal-ev-claim-coverage
  "Scenarios exercising the :appeal-decision-rationality equilibrium check,
   with the expected equilibrium verdict per regime."
  {"S-DR-097-appeal-ev-safe-calibrated" :pass
   "S-DR-098-appeal-ev-under-deterred"  :fail
   "S-DR-099-appeal-ev-correct-blocked" :fail})

(defn- appeal-decision-rationality-check
  "Verify that the three appeal expected-value scenarios were evaluated by the
   :appeal-decision-rationality equilibrium check and produced the expected
   verdict per regime:
     S-DR-097 (well-calibrated)  → :pass  (correct can appeal, wrong deterred)
     S-DR-098 (under-deterred)   → :fail  (wrong resolvers profitably appeal)
     S-DR-099 (correct-blocked)  → :fail  (correct resolvers cannot appeal)

   Reads the equilibrium result carried on each scenario entry under
   :checks :theory :result :equilibrium-results. Returns reviewer-readable
   assertions per scenario."
  [results]
  (let [by-id (group-by (comp str/lower-case (fn [x] (or (:scenario-id x) ""))) results)
        assertions
        (mapv (fn [[scenario-id expected-verdict]]
                (let [result (first (get by-id (str/lower-case scenario-id)))
                      theory-result (get-in result [:checks :theory :result])
                      eq-result (get-in theory-result [:equilibrium-results :appeal-decision-rationality])
                      actual-verdict (:status eq-result)]
                  {:scenario/id scenario-id
                   :scenario/present? (boolean result)
                   :equilibrium/evaluated? (boolean eq-result)
                   :equilibrium/actual-verdict actual-verdict
                   :equilibrium/expected-verdict expected-verdict
                   :holds? (and result
                                eq-result
                                (= expected-verdict actual-verdict))}))
              appeal-ev-claim-coverage)
        violations (->> assertions
                        (keep (fn [assertion]
                                (when-not (:holds? assertion)
                                  {:type :appeal-ev-equilibrium-mismatch
                                   :scenario/id (:scenario/id assertion)
                                   :message "Appeal EV scenario did not produce the expected :appeal-decision-rationality verdict"
                                   :details (dissoc assertion :holds?)})))
                        vec)]
    (if (empty? results)
      {:outcome :not-exercised
       :violations [{:type :missing-appeal-ev-results
                     :message "No scenario results were supplied for appeal EV claim evaluation"}]
       :assertions []}
      {:holds? (empty? violations)
       :violations violations
       :assertions assertions})))

(defn evaluators
  "Explicit evaluator registry: claim id -> {:scope :check}."
  []
  {
   ;; reversal-slashing-v1 pack: benchmark-scoped so each claim verifies its
   ;; own registered scenario coverage rather than treating unrelated scenarios
   ;; as evidence for every reversal property.
   :claim/reversal-reviewer-due-process
   {:scope :benchmark
    :check (fn [ctx]
             (reversal-claim-check :claim/reversal-reviewer-due-process (:benchmark/results ctx)))}

   :claim/reversal-slash-conservation
   {:scope :benchmark
    :check (fn [ctx]
             (reversal-claim-check :claim/reversal-slash-conservation (:benchmark/results ctx)))}

   :claim/vindication-stability
   {:scope :benchmark
    :check (fn [ctx]
             (reversal-claim-check :claim/vindication-stability (:benchmark/results ctx)))}

   :claim/challenge-bounty-correctness
   {:scope :benchmark
    :check (fn [ctx]
             (reversal-claim-check :claim/challenge-bounty-correctness (:benchmark/results ctx)))}

   :claim/governance-force-reversal-authorized
   {:scope :benchmark
    :check (fn [ctx]
             (reversal-claim-check :claim/governance-force-reversal-authorized (:benchmark/results ctx)))}

   ;; reversal-slashing-v1 pack: economic rationality of slash-appeal decisions,
   ;; evaluated against the :appeal-decision-rationality equilibrium results
   ;; carried on the S-DR-097/098/099 scenario entries.
   :claim/appeal-decision-rationality
   {:scope :benchmark
    :check (fn [ctx]
             (appeal-decision-rationality-check (:benchmark/results ctx)))}})
