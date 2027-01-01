(ns resolver-sim.protocols.sew.scenario-resources-test
  "Sew owns its scenario resources under resources/scenarios/edn. These checks
   guard the layout: every file parses, destination paths are unique
   case-insensitively (case-insensitive filesystems must not collide), scenario
   ids are unique within each directory, and the restricted S99 scenario is
   never present. These checks make no claim that a scenario replays or passes:
   the S19 EDN copy is a known stale definition (see scenarios/MIGRATION.md)."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]))

(def ^:private root-name "scenarios/edn")

(defn- scenario-files []
  (let [root (io/file (io/resource root-name))]
    (->> (file-seq root)
         (filter #(and (.isFile ^java.io.File %) (str/ends-with? (.getName ^java.io.File %) ".edn")))
         (map (fn [^java.io.File f]
                {:rel (str/replace (.getPath f) (str (.getPath root) "/") "")
                 :file f})))))

(def ^:private bundle-files
  "Files that bundle several scenarios in one vector (pre-existing shape)."
  #{"S12_governance-snapshot-isolation.edn"})

(defn- ids-of [data]
  (cond (map? data) (keep identity [(or (:scenario-id data) (:scenario/id data))])
        (sequential? data) (mapcat ids-of data)
        :else []))

(deftest scenario-resources-are-present-and-parse
  (let [files (scenario-files)]
    (is (> (count files) 250) "Sew carries its own scenario corpus")
    (doseq [{:keys [rel file]} files]
      (testing rel
        (let [data (edn/read-string (slurp file))]
          (is (or (map? data) (and (bundle-files (.getName ^java.io.File file)) (sequential? data)))))))))

(deftest destination-paths-are-unique-case-insensitively
  (let [dupes (->> (scenario-files)
                   (group-by (comp str/lower-case :rel))
                   (filter (fn [[_ v]] (> (count v) 1)))
                   (map first))]
    (is (empty? dupes) (str "case-insensitive path collisions: " (vec dupes)))))

(defn- export-key
  "kebab-case source files and their snake_case generated exports share a key."
  [^String name]
  (-> name str/lower-case (str/replace "-" "_")))

(deftest scenario-ids-repeat-only-between-a-source-and-its-export
  ;; Historical ids are preserved. Within a directory an id may appear in more
  ;; than one file only for the kebab/snake export pair of the same scenario, or
  ;; for the bundle file that aggregates S12a/S12b.
  (let [by-dir (group-by (fn [{:keys [^java.io.File file]}] (.getParent file)) (scenario-files))]
    (doseq [[dir files] by-dir
            :let [entries (for [{:keys [^java.io.File file]} files
                                :when (not (bundle-files (.getName file)))
                                id (ids-of (edn/read-string (slurp file)))]
                            [id (export-key (.getName file))])
                  keys-by-id (reduce (fn [m [id k]] (update m id (fnil conj #{}) k)) {} entries)
                  bad (filter (fn [[_ ks]] (> (count ks) 1)) keys-by-id)]]
      (is (empty? bad) (str dir " same id in unrelated files: " (vec (map first bad)))))))

(deftest restricted-scenario-is-absent
  (is (not-any? #(str/starts-with? (.getName ^java.io.File (:file %)) "S99_")
                (scenario-files))
      "S99 stays outside generated or published resources pending security review"))

(def ^:private known-stale-definitions
  "Byte-identical copies of old definitions that do not replay to a pass. They
   are checked for layout only; the authoritative definition lives elsewhere."
  {"S19_dr3-kleros-escalation-rejected-l0-resolves.edn"
   "old definition; fixed definition is invariant-scenarios baseline/s19 (Sew PR #27)"})

(deftest known-stale-definitions-are-layout-checked-only
  (let [names (set (map (comp #(.getName ^java.io.File %) :file) (scenario-files)))]
    (doseq [[stale-name _] known-stale-definitions]
      (is (contains? names stale-name)
          (str stale-name " is listed as stale but not present; update MIGRATION.md and this list")))))
