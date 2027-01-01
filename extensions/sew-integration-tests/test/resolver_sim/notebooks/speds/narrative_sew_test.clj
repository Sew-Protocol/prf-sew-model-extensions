(ns resolver-sim.notebooks.speds.narrative-sew-test
  "Evidence-backed narrative frame checks on the Sew S115 fixture scenario.

   Moved from the PRF repository (notebooks/speds/narrative_test.clj): the
   `s115-claim-deferred-yield-recovery` scenario is Sew-owned. The same three
   loop checks (frame build, claim sources, determinism) applied in PRF to the
   generic eq-v scenarios are applied here to S115."
  (:require [clojure.test :refer [deftest is testing]]
            [resolver-sim.notebook-support.speds.data :as data]
            [resolver-sim.notebook-support.speds.narrative :as n]))

(def sew-scenario-ids
  ["scenarios/s115-claim-deferred-yield-recovery"]) ; no guards (different suite)

(defn- real-artifacts []
  {:coverage (data/load-coverage)
   :all-traces (data/load-all-traces)
   :golden-reports (data/load-all-golden-reports)})

(defn- collect-claims [x]
  (if (map? x)
    (if (contains? x :claim/basis)
      [x]
      (mapcat collect-claims (vals x)))
    (if (coll? x) (mapcat collect-claims x) [])))

(deftest sew-real-scenarios-build-frames
  (testing "the Sew scenario builds a frame through the same pipeline"
    (let [arts (real-artifacts)]
      (doseq [sid sew-scenario-ids]
        (let [frame (n/build-frame arts sid)]
          (is (= "speds.frame.v1" (:frame/schema frame)))
          (is (= sid (:scenario/id frame)))
          (is (string? (:scenario/title frame))))))))

(deftest sew-every-substantive-claim-has-identifiable-source
  (testing "observed/derived claims always carry a non-empty source"
    (let [arts (real-artifacts)]
      (doseq [sid sew-scenario-ids
              claim (collect-claims (n/build-frame arts sid))]
        (is (contains? n/claim-bases (:claim/basis claim))
            (str "invalid basis " (:claim/basis claim) " in " sid))
        (when (not= :not-measured (:claim/basis claim))
          (is (seq (:claim/source claim))
              (str "claim " (:claim/id claim) " in " sid
                   " has basis " (:claim/basis claim) " but no source")))))))

(deftest sew-real-frame-is-deterministic
  (testing "build-frame is deterministic for identical input"
    (let [arts (real-artifacts)]
      (doseq [sid sew-scenario-ids]
        (is (= (n/build-frame arts sid) (n/build-frame arts sid)))))))
