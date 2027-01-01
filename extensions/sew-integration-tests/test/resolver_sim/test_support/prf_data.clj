(ns resolver-sim.test-support.prf-data
  "Resolve PRF-owned benchmark data (evaluation/ and data/) from the
   org.protocol-robustness/benchmark-data classpath resource package instead of
   a PRF checkout in the working directory."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]))

(defn path
  "Filesystem path for a PRF repo-relative data path such as
   \"evaluation/scenarios/edn/S02.edn\" or \"data/params/x.edn\". Resource names
   are relative to those directories. Throws if the resource is not a file URL
   on the classpath."
  [repo-relative]
  (let [resource-name (str/replace-first repo-relative #"^(evaluation|data)/" "")
        url (or (io/resource repo-relative) (io/resource resource-name))]
    (when-not (and url (= "file" (.getProtocol url)))
      (throw (ex-info "PRF data resource not available as a file; is org.protocol-robustness/benchmark-data on the classpath?"
                      {:path repo-relative :resource resource-name})))
    (.getPath (io/file (.toURI url)))))
