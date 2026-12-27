(ns resolver-sim.protocols.sew.suites-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [resolver-sim.protocols.sew.suites :as suites]))

(defn- resource-name [p] (str/replace-first p "resource:" ""))

(deftest sew-suites-are-complete
  (is (= 12 (count suites/suites)))
  (doseq [[k d] suites/suites]
    (is (= "sew-v1" (:protocol-id d)) (str k))
    (is (seq (:paths d)) (str k))
    (is (nil? (:scenario-ids d)) "explicit resource paths, no PRF-side id resolution")))

(deftest every-sew-owned-path-resolves-from-sew-resources
  (doseq [[k d] suites/suites
          p (:paths d)
          :when (str/starts-with? p "resource:scenarios/")]
    (is (some? (io/resource (resource-name p))) (str k " " p))))

(deftest paths-are-unique-within-a-suite
  (doseq [[k d] suites/suites]
    (is (apply distinct? (:paths d)) (str k))))

(defn- scenario-id [p]
  (when-let [r (io/resource (resource-name p))]
    (let [d (edn/read-string (slurp r))]
      (when (map? d) (or (:scenario/id d) (:id d))))))

(deftest no-suite-selects-both-copies-of-one-scenario-id
  ;; A kebab source and its snake_case export share an id; a suite must pick
  ;; exactly one so a consumer can never silently run the wrong copy.
  (doseq [[k d] suites/suites
          :let [ids (keep scenario-id (filter #(str/starts-with? % "resource:scenarios/") (:paths d)))]]
    (is (= (count ids) (count (distinct ids))) (str k " selects a scenario id twice"))))
