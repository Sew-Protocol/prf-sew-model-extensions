(ns resolver-sim.benchmark.sew-pack-registry-test
  "Sew validates the benchmark packs it owns against its own pack registry
   (packages/sew-protocol-model/resources/benchmarks/packs/sew/registry.edn)
   and its own suite registry. PRF validates only its generic packs; the
   Sew-workload benchmarks (deterministic replay, evidence integrity, force
   authorisation custody) moved here with their ids unchanged."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [resolver-sim.protocols.sew.suites :as sew-suites]
            [resolver-sim.scenario.suites :as suites]))

(def ^:private pack-dir
  "../../packages/sew-protocol-model/resources/benchmarks/packs/sew")

(defn- read-edn [file] (edn/read-string (slurp file)))

(def ^:private registry (read-edn (io/file pack-dir "registry.edn")))

(def ^:private entries (:benchmarks registry))

(defn- manifest [entry] (read-edn (io/file pack-dir (:benchmark/file entry))))

(deftest registry-is-the-sew-pack
  (is (= :pack/sew (:pack/id registry)))
  (is (= :spec/pack-registry-v1 (:registry/spec registry)))
  (is (= (count entries) (count (distinct (map :benchmark/id entries))))
      "benchmark ids are unique within the Sew pack registry")
  (is (every? keyword? (map :benchmark/id entries))))

(deftest every-registered-manifest-exists-and-agrees-with-the-registry
  (doseq [entry entries]
    (let [file (io/file pack-dir (:benchmark/file entry))]
      (testing (str (:benchmark/id entry))
        (is (.isFile file) (str "manifest file " (:benchmark/file entry)))
        (when (.isFile file)
          (let [m (manifest entry)]
            (is (= (:benchmark/id entry) (:benchmark/id m)) "manifest id matches registry id")
            (is (contains? #{:active :experimental :deprecated} (:benchmark/status entry)))
            (is (integer? (:benchmark/version m)) "manifest declares an integer version")
            (when (= :active (:benchmark/status entry))
              (is (= :active (:benchmark/status m))
                  "an active registry entry declares :active in its manifest"))
            (when (= :deprecated (:benchmark/status entry))
              (is (:deprecated-on entry))
              (is (some #(= (:replaced-by entry) (:benchmark/id %)) entries)
                  "a deprecated benchmark names a replacement in this pack"))))))))

(deftest every-manifest-file-is-registered
  (let [registered (set (map :benchmark/file entries))
        on-disk (->> (.listFiles (io/file pack-dir))
                     (map #(.getName ^java.io.File %))
                     (filter #(str/ends-with? % ".edn"))
                     (remove #{"registry.edn"}))]
    (is (empty? (remove registered on-disk))
        "no unregistered manifest file in the Sew pack directory")))

(deftest every-manifest-suite-resolves-in-the-sew-suite-registry
  (let [suite-registry (sew-suites/registry)]
    (doseq [entry entries
            :let [m (manifest entry)
                  suite (:benchmark/scenario-suite m)]]
      (testing (str (:benchmark/id entry))
        (is (some? suite) "manifest declares a scenario suite")
        (is (seq (suites/suite-paths suite-registry suite))
            (str "suite " suite " resolves under the Sew suite registry"))))))

(deftest pack-capabilities-reference-registered-benchmarks
  (let [ids (set (map :benchmark/id entries))]
    (doseq [capability (:pack/capabilities registry)
            id (:capability/benchmarks capability)]
      (is (contains? ids id) (str (:capability/id capability) " references " id)))))

(deftest moved-benchmark-ids-are-unchanged-and-not-in-the-prf-pack
  (let [ids (set (map :benchmark/id entries))
        prf-registry (some-> (io/resource "benchmarks/packs/prf-core/registry.edn") slurp edn/read-string)]
    (is (every? ids [:benchmark/prf-deterministic-replay-v1
                     :benchmark/prf-evidence-integrity-v1
                     :benchmark/force-authorisation-custody-v1]))
    (when prf-registry
      (is (empty? (filter ids (map :benchmark/id (:benchmarks prf-registry))))
          "a benchmark id is owned by exactly one pack registry"))))

(deftest force-authorisation-custody-identity
  (let [entry (first (filter #(= :benchmark/force-authorisation-custody-v1 (:benchmark/id %)) entries))
        m (manifest entry)]
    (is (= "force-authorisation-custody-v1.edn" (:benchmark/file entry)))
    (is (= :experimental (:benchmark/status entry)))
    (is (= :protocol/sew (:benchmark/protocol m)))
    (is (= :suite/force-authorisation-custody-v1 (:benchmark/scenario-suite m)))
    (is (= {:provider/id :protocol/sew
            :suite/id :suite/sew-force-authorisation-custody-v1}
           (:benchmark/suite-provider m)))
    (is (some? (:benchmark/capability m)))
    (is (some? (:benchmark/subject-kind m)))))
