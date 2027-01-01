(ns resolver-sim.notebooks.sew-owned-load-test
  "Sew owns the validation of the notebooks that need Sew namespaces.

   PRF's standalone notebook lane delegates these notebooks to Sew
   (data/notebook-delegations.edn in PRF). This test loads each one, in a fresh
   JVM with this test's own classpath, against the pinned prf-notebooks sources,
   so delegating them does not lose load coverage."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]])
  (:import [java.util.concurrent TimeUnit]))

(def ^:private registry (edn/read-string (slurp "data/sew-owned-notebooks.edn")))
(def ^:private timeout-seconds 600)

(defn- load-in-fresh-jvm
  "Require ns-sym in a new JVM using this process's classpath. Returns
   {:exit n-or-:timeout :output string}."
  [ns-sym]
  (let [java (str (System/getProperty "java.home") "/bin/java")
        pb (doto (ProcessBuilder. ^java.util.List
                  [java "-cp" (System/getProperty "java.class.path")
                   "clojure.main" "-e" (str "(require '" ns-sym ")")])
             (.redirectErrorStream true))
        proc (.start pb)
        out (future (slurp (.getInputStream proc)))]
    (if (.waitFor proc (long timeout-seconds) TimeUnit/SECONDS)
      {:exit (.exitValue proc) :output @out}
      (do (.destroyForcibly proc) {:exit :timeout :output (deref out 5000 "")}))))

(deftest registry-sources-are-on-the-classpath
  (testing "every Sew-owned notebook source resolves from the pinned prf-notebooks"
    (doseq [{:keys [path]} (:notebooks registry)]
      (is (some? (io/resource path)) path))))

(deftest sew-owned-notebooks-load
  (let [results (doall (pmap (fn [{:keys [ns] :as nb}] (assoc nb :result (load-in-fresh-jvm ns)))
                             (:notebooks registry)))]
    (doseq [{:keys [ns result known-blocker]} results]
      (if known-blocker
        (is (and (not= 0 (:exit result)) (str/includes? (:output result) known-blocker))
            (str ns " is marked blocked by \"" known-blocker "\" but now: exit "
                 (:exit result) ". Remove :known-blocker if fixed.\n"
                 (apply str (take-last 1500 (:output result)))))
        (is (= 0 (:exit result))
            (str ns " failed to load:\n" (apply str (take-last 1500 (:output result)))))))))

(deftest prf-delegations-are-owned-here
  (testing "every :sew delegation in PRF's list is validated here (and vice versa)"
    (let [r (io/resource "data/notebook-delegations.edn")]
      (is (some? r) "PRF's data/notebook-delegations.edn must be on the classpath; absence must not pass silently")
      (when r
        (let [delegated (->> (:delegations (edn/read-string (slurp r)))
                             (filter #(= :sew (:owner %)))
                             (map :path)
                             set)
              owned (set (map :path (:notebooks registry)))]
          (is (seq delegated))
          (is (= delegated owned)))))))
