(ns resolver-sim.protocols.sew.extension-manifest
  "Rooted extension descriptors for the Sew protocol model. Semantic operation
   and composition declarations live beside their implementation and are
   committed by PRF capability, package, and resolution roots."
  (:require [resolver-sim.extensions.registry :as registry]
            [resolver-sim.protocols.sew.semantic-contract :as semantic-contract]))

(def custody-execution-capability
  {:capability/kind :sew/force-authorisation
   :capability/id :force-authorisation/custody-execution-v1
   :capability/version 1
   :capability/contract-version 1
   :entrypoint 'resolver-sim.protocols.sew.semantic-contract/semantic-operation-class
   :input-schema :sew/force-authorised-custody-execution-input.v1
   :output-schema :sew/force-authorised-custody-execution-result.v1
   :verification/contract :sew/force-authorisation-governed-provenance.v1
   :semantic-operation-classes semantic-contract/force-authorisation-operation-classes
   :semantic-composition/modules semantic-contract/semantic-composition-modules
   :semantic-composition/policy-schema-refs
   semantic-contract/force-authorisation-policy-schema-refs
   :composition-contract
   {:composition-contract/version 1
    :composition/input {:schema-ref :sew/force-authorised-custody-execution-input.v1
                        :semantic-type :force-authorisation-command}
    :composition/output {:schema-ref :sew/force-authorised-custody-execution-result.v1
                         :semantic-type :force-authorisation-record}}
   :declared-dependencies []})

(def package
  {:extension/id :sew/model-extensions
   :extension/version "0.1.0"
   :extension/api-version 1
   :extension/manifest-version 1
   :extension/license "Apache-2.0"
   :extension/maintainers ["Sew model extensions"]
   :extension/support-policy :extension-owned
   :extension/funding-status :extension-owned
   :extension/status {:lifecycle :candidate :distribution :source-candidate
                      :conformance :partial :reproduction :source-pinned
                      :verification :in-repository :maintenance :supported
                      :adoption :single-adapter}
   :extension/capabilities [custody-execution-capability]})

(defn install
  "Register the Sew model's capability declarations in an extension map.
   Selection remains explicit; installation alone does not activate them."
  [extension-map]
  (registry/register-package extension-map package))

(defn installed?
  "True when the explicit extension map contains this package's capability."
  [extension-map]
  (boolean
   (registry/capability-descriptor
    extension-map
    (:capability/kind custody-execution-capability)
    (:capability/id custody-execution-capability))))
