;; Bounded, query-based readiness check for the disposable XTDB CI container.
;; Succeeds only when `SELECT 1` returns through the same datasource the tests use.
;; Usage: java -cp "$(clojure -Srepro -A:test -Spath)" clojure.main scripts/wait_for_xtdb.clj
(require '[next.jdbc :as jdbc]
         '[resolver-sim.db.xtdb :as xtdb])

(def ^:private attempts 60)
(def ^:private pause-ms 2000)

(defn- endpoint []
  (cond-> {}
    (System/getenv "XTDB_HOST") (assoc :host (System/getenv "XTDB_HOST"))
    (System/getenv "XTDB_PORT") (assoc :port (Long/parseLong (System/getenv "XTDB_PORT")))))

(defn- ready? []
  (try
    (let [row (jdbc/execute-one! (xtdb/->datasource (endpoint)) ["SELECT 1 AS ok"])]
      (some? row))
    (catch Exception e
      (println "not ready:" (.getMessage e))
      false)))

(loop [n 1]
  (cond
    (ready?) (do (println "XTDB ready after" n "attempt(s)") (System/exit 0))
    (>= n attempts) (do (println "XTDB not ready after" attempts "attempts")
                        (System/exit 1))
    :else (do (Thread/sleep pause-ms) (recur (inc n)))))
