(ns resolver-sim.protocols.sew.held-operation-classes
  "Rooted Sew declarations for held-custody semantic operation classes.

   Current Sew lifecycle callers perform ordinary held mutations. Keeping
   their declarations in a versioned capability makes them admissible under
   PRF's fail-closed held-admission API without weakening unknown-operation
   rejection."
  (:require [resolver-sim.extensions.registry :as registry]
            [resolver-sim.extensions.resolution :as resolution]))

(def operation-classes
  {:sew/resolver-yield-accrued :ordinary
   :sew/deferred-yield-reserved :ordinary
   :sew/escrow-principal-deposited :ordinary
   :sew/yield-accrued :ordinary
   :sew/appeal-bond-posted :ordinary})

(def operation-capability
  {:capability/kind :sew/held-custody
   :capability/id :sew/held-operation-classes-v1
   :capability/version 1
   :capability/contract-version 1
   :entrypoint 'clojure.core/identity
   :semantic-operation-classes operation-classes})

(def operation-package
  {:extension/id :sew/held-operation-classes
   :extension/version "1.0.0"
   :extension/api-version 1
   :extension/manifest-version 1
   :extension/capabilities [operation-capability]
   :extension/license "Apache-2.0"
   :extension/maintainers ["Sew Protocol"]
   :extension/support-policy :extension-owned
   :extension/funding-status :extension-owned
   :extension/status {:lifecycle :candidate
                      :distribution :source-candidate
                      :conformance :partial
                      :reproduction :source-pinned
                      :verification :in-repository
                      :maintenance :supported
                      :adoption :single-adapter}})

(def operation-capability-key
  [(:capability/kind operation-capability)
   (:capability/id operation-capability)])

(defn rooted-operation-resolution
  "Build the verified, rooted Sew declaration used by held-mutation admission.

   This resolution is derived from the immutable Sew package descriptor; it
   never reads scenario or mutable global-registry input. Unknown operation ids
   remain unclassified and are rejected by PRF core."
  []
  (let [extension-map (registry/register-package
                       (registry/empty-extension-map) operation-package)
        result (resolution/resolve-requested extension-map
                                             [operation-capability-key])]
    (when-not (:valid? result)
      (throw (ex-info "Sew held-operation declaration failed to resolve"
                      {:reason :sew/held-operation-resolution-invalid
                       :errors (:errors result)})))
    result))
