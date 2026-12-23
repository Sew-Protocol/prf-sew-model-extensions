(ns resolver-sim.protocols.sew.operation-selection
  "Explicit, rooted selection of Sew's operation capability for scenario runs.

   Held-custody admission classifies an operation only through the rooted
   extension resolution carried by the world. A scenario run therefore has to
   select Sew's capability explicitly; nothing is assumed by default. This
   namespace builds that selection from Sew's own manifest and composes it
   through PRF's authoritative composition, exactly as the package tests do."
  (:require [resolver-sim.composition.semantic :as semantic]
            [resolver-sim.extensions.registry :as registry]
            [resolver-sim.protocols.sew.extension-manifest :as extension-manifest]))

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
    (throw (ex-info "Sew operation capability did not compose"
                    {:violations (:violations composition-result)}))))

(def operation-composition
  "Semantic composition selecting Sew's operation capability."
  (merge (semantic/portable-body composition-record)
         {:selected-capabilities (:selected-capabilities composition-record)
          :action-modules (:action-modules composition-record)
          :state-modules (:state-modules composition-record)
          :invariant-modules (:invariant-modules composition-record)}))

(def operation-resolution
  "Rooted extension resolution committing Sew's operation classes."
  (:resolution composition-record))

(defn selected-scenario
  "Attach an explicit semantic composition and matching operation resolution to
   `scenario`."
  [scenario]
  (-> scenario
      (assoc :semantic-composition operation-composition)
      (assoc-in [:protocol-params :operation-resolution] operation-resolution)))
