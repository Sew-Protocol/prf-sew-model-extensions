(ns resolver-sim.validation.scenario-registry-main-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [resolver-sim.validation.scenario-registry :as sut]))

(defn- run [allow?]
  (let [out (java.io.StringWriter.)
        err (java.io.StringWriter.)
        code (binding [*out* out *err* err] (sut/report-and-exit-code allow?))]
    {:code code :out (str out) :err (str err)}))

(deftest unavailable-invariant-registry-is-visible-and-fails-by-default
  (let [{:keys [code out err]} (run false)]
    (is (= 1 code))
    (is (str/includes? out "Invariant scenarios: UNAVAILABLE"))
    (is (str/includes? out "INCOMPLETE"))
    (is (str/includes? err "--allow-unavailable-invariants"))))

(deftest explicit-flag-accepts-unavailable-but-still-prints-it
  (let [{:keys [code out]} (run true)]
    (is (= 0 code))
    (is (str/includes? out "Invariant scenarios: UNAVAILABLE"))))
