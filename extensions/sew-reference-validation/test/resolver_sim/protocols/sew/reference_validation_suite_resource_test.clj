(ns resolver-sim.protocols.sew.reference-validation-suite-resource-test
  "The reference-validation-v1 suite is Sew-owned (moved byte-for-byte from
   PRF). These checks pin its internal hash bindings and scenario references."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]])
  (:import [java.security MessageDigest]))

(def suite-root "evaluation/suites/reference-validation-v1")

(defn- suite-file ^java.io.File [rel]
  (some-> (io/resource (str suite-root "/" rel)) io/as-file))

(defn- sha256-hex [^java.io.File f]
  (let [md (MessageDigest/getInstance "SHA-256")]
    (apply str (map #(format "%02x" %) (.digest md (java.nio.file.Files/readAllBytes (.toPath f)))))))

(deftest manifest-lists-seven-canonical-scenarios-that-resolve
  (let [manifest (edn/read-string (slurp (suite-file "manifest.edn")))]
    (is (= "reference-validation-v1" (:suite/id manifest)))
    (is (= 7 (count (:scenarios manifest))))
    (doseq [{:keys [id simulator/scenario-path]} (:scenarios manifest)]
      (is (io/resource scenario-path) (str id " scenario resource " scenario-path)))))

(deftest expected-and-actual-aggregates-match-their-pinned-hashes
  (doseq [dir ["expected" "actual"]
          base ["summary" "scenario-results" "invariants" "economic-results" "evidence-matrix"]]
    (testing (str dir "/" base)
      (let [json (suite-file (str dir "/" base ".json"))
            pin (suite-file (str dir "/" base ".sha256"))]
        (is (some? json))
        (is (some? pin))
        (is (= (str/trim (slurp pin)) (sha256-hex json)))))))

(deftest expected-traces-match-their-pinned-hashes
  (let [traces (.listFiles (suite-file "expected/traces"))
        jsons (filter #(re-find #"\.trace\.json$" (.getName ^java.io.File %)) traces)]
    (is (= 8 (count jsons)))
    (doseq [^java.io.File json jsons]
      (let [pin (io/file (.getParentFile json)
                         (str/replace (.getName json) #"\.json$" ".sha256"))]
        (is (.isFile pin) (.getName json))
        (is (= (str/trim (slurp pin)) (sha256-hex json)) (.getName json))))))

(deftest negative-control-a-tampered-file-would-not-match-its-pin
  (let [json (suite-file "expected/summary.json")
        pin (str/trim (slurp (suite-file "expected/summary.sha256")))]
    (is (not= pin (sha256-hex (suite-file "expected/scenario-results.json"))))
    (is (= pin (sha256-hex json)))))
