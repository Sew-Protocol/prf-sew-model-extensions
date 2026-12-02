(ns resolver-sim.lab.api
  "Sew-owned adapter that composes the core Assurance Lab HTTP transport with
   Sew's fixed experiment registry and subprocess runner. Visitor data never
   selects a namespace, command, or implementation."
  (:require [resolver-sim.lab.exec :as lab-exec]
            [resolver-sim.lab.http :as lab-http]
            [resolver-sim.lab.registry :as registry]
            [resolver-sim.lab.runner :as runner]))

(def adapter
  {:experiments
   (fn [] (mapv registry/experiment->public registry/experiments))

   :find-experiment
   (fn [id]
     (some-> (registry/find-experiment id) registry/experiment->public))

   :generate-run-id runner/generate-run-id

   :run-experiment!
   (fn [request run-id options]
     (lab-exec/run-experiment!
      request run-id
      (assoc options :runner-main 'resolver-sim.lab.runner)))})

(defn start!
  "Start the core Lab HTTP server with the fixed Sew experiment adapter."
  ([] (lab-http/start! {:adapter adapter}))
  ([options] (lab-http/start! (assoc options :adapter adapter))))

(defn -main
  "Sew service entry point. The generic core HTTP namespace has no standalone
   main because it requires an explicit application adapter."
  [& args]
  (let [server (if (seq args)
                 (start! {:port (parse-long (first args))})
                 (start!))]
    (.addShutdownHook (Runtime/getRuntime)
                      (Thread. (fn [] (.stop server))))))
