(ns resolver-sim.protocols.sew.suites-test
  (:require [clojure.java.io :as io]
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
