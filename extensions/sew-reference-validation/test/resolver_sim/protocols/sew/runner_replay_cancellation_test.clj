(ns resolver-sim.protocols.sew.runner-replay-cancellation-test
  (:require [clojure.test :refer [deftest is]]
            [resolver-sim.contract-model.replay :as replay]
            [resolver-sim.protocols.sew :as sew]
            [resolver-sim.protocols.sew.runner-replay :as runner-replay]))

(deftest runner-adapter-forwards-trusted-cancellation-runtime
  (let [scenario {:scenario-id "trusted-cancellation-runtime"}
        runtime {:deployment/root "trusted-deployment"
                 :store :trusted-store
                 :store/key "trusted-world"}
        observed (atom nil)]
    (with-redefs [replay/replay-with-protocol
                  (fn [protocol scenario* options]
                    (reset! observed {:protocol protocol
                                      :scenario scenario*
                                      :options options})
                    :replayed)]
      (is (= :replayed
             (runner-replay/replay-with-sew-protocol
              scenario {:cancellation/execution runtime}))))
    (is (= {:protocol sew/protocol
            :scenario scenario
            :options {:cancellation/execution runtime}}
           @observed))))
