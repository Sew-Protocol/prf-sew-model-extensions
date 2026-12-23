(ns resolver-sim.protocols.sew.test-support.operation-resolution
  "Explicit rooted Sew operation selection for protocol-level tests."
  (:require [resolver-sim.extensions.registry :as registry]
            [resolver-sim.extensions.resolution :as resolution]
            [resolver-sim.composition.semantic :as semantic]
            [resolver-sim.protocols.protocol :as protocol]
            [resolver-sim.protocols.sew.extension-manifest :as extension-manifest]
            [resolver-sim.protocols.sew.types :as types]))

(def ^:private schemas
  {:sew/force-authorised-custody-execution-input.v1 "sha256:sew-test-input"
   :sew/force-authorised-custody-execution-result.v1 "sha256:sew-test-output"
   :sew/force-authorisation-governed-provenance.v1 "sha256:sew-test-policy"})

(def ^:private extension-map
  (extension-manifest/install (registry/empty-extension-map)))

(def ^:private composition-result
  (semantic/compose-authoritative
   :production-governed
   [[:sew/force-authorisation :force-authorisation/custody-execution-v1]]
   {:schemas schemas}
   extension-map))

(def ^:private composition-record
  (if (:valid? composition-result)
    (:composition composition-result)
    (throw (ex-info "Sew operation test capability did not compose"
                    {:violations (:violations composition-result)}))))

(def ^:private operation-composition
  (merge (semantic/portable-body composition-record)
         {:selected-capabilities (:selected-capabilities composition-record)
          :action-modules (:action-modules composition-record)
          :state-modules (:state-modules composition-record)
          :invariant-modules (:invariant-modules composition-record)}))

(def ^:private operation-resolution
  (:resolution composition-record))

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
  (let [scenario (assoc scenario :semantic-composition operation-composition)
        protocol-params (assoc (:protocol-params scenario)
                               :operation-resolution operation-resolution)]
    (assoc scenario :protocol-params protocol-params)))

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
