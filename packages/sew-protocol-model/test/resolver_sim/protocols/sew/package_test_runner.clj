(ns resolver-sim.protocols.sew.package-test-runner
  "Run the Sew model package tests with its selected optional integrations."
  (:require [clojure.java.io :as io]
            [clojure.test :as test]
            [resolver-sim.protocols.sew.pro-rata.economics-extension]
            [resolver-sim.protocols.sew.yield-extension]
            [resolver-sim.protocols.sew.test-support.operation-resolution :as operation-resolution]))

(defn- test-namespaces []
  (->> (file-seq (io/file "test"))
       (filter #(and (.isFile %) (.endsWith (.getName %) "_test.clj")))
       (map (fn [file]
              (with-open [reader (java.io.PushbackReader. (io/reader file))]
                (second (read reader)))))
       sort
       vec))

(defn- exclude-known-gaps!
  "Tests tagged ^{:known-gap reason} are reported and not run; the reason is the
   recorded gap, so an exclusion is never silent."
  [namespaces]
  (doseq [namespace namespaces
          [_ v] (ns-interns namespace)
          :let [reason (:known-gap (meta v))]
          :when reason]
    (println "KNOWN GAP (excluded):" (str namespace "/" (:name (meta v))) "-" reason)
    (alter-meta! v dissoc :test)))

(defn -main [& _]
  (let [namespaces (test-namespaces)]
    (doseq [namespace namespaces]
      (require namespace))
    (exclude-known-gaps! namespaces)
    (let [{:keys [fail error]}
          (operation-resolution/run-with-selected-operation-resolution
           #(apply test/run-tests namespaces))]
      (System/exit (+ fail error)))))
