(ns resolver-sim.protocols.sew.test-support.operation-resolution
  "Explicit rooted Sew operation selection for protocol-level tests."
  (:require [resolver-sim.protocols.protocol :as protocol]
            [resolver-sim.protocols.sew.operation-selection :as selection]
            [resolver-sim.protocols.sew.types :as types]))

(def ^:private operation-resolution selection/operation-resolution)

(defn empty-world
  "Sew world fixture with an explicitly selected, rooted Sew operation capability."
  ([] (assoc (types/empty-world)
             :operation-resolution operation-resolution))
  ([initial-time]
   (assoc (types/empty-world initial-time)
          :operation-resolution operation-resolution)))

(defn selected-scenario
  "Attach an explicit semantic composition and matching operation resolution."
  [scenario]
  (selection/selected-scenario scenario))

(defn init-world
  "Initialize a Sew protocol test world with explicit operation capability selection."
  [adapter scenario]
  (protocol/init-world adapter (selected-scenario scenario)))

(defn run-with-selected-operation-resolution
  "Run package tests with Sew's operation capability explicitly selected in
   each low-level empty-world fixture. Production constructors remain unchanged."
  [run-tests-fn]
  (let [original-empty-world types/empty-world]
    (with-redefs [types/empty-world
                  (fn
                    ([] (assoc (original-empty-world)
                               :operation-resolution operation-resolution))
                    ([initial-time]
                     (assoc (original-empty-world initial-time)
                            :operation-resolution operation-resolution)))]
      (run-tests-fn))))
