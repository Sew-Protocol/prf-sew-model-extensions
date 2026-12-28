(ns resolver-sim.test-support.sew-packs
  "Resolve Sew-owned benchmark pack manifests from the Sew protocol-model
   resources (benchmarks/packs/sew/), which is where the Sew pack registry and
   every Sew-run benchmark manifest live."
  (:require [clojure.java.io :as io]))

(defn path
  "Filesystem path of the Sew pack manifest file `file-name`
   (e.g. \"deterministic-replay-v1.edn\"). Throws if it is not a file resource."
  [file-name]
  (let [resource-name (str "benchmarks/packs/sew/" file-name)
        url (io/resource resource-name)]
    (when-not (and url (= "file" (.getProtocol url)))
      (throw (ex-info "Sew pack manifest is not available as a file on the classpath"
                      {:resource resource-name})))
    (.getPath (io/file (.toURI url)))))
