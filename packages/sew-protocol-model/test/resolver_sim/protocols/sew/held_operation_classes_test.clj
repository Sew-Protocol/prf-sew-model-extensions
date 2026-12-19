(ns resolver-sim.protocols.sew.held-operation-classes-test
  (:require [clojure.test :refer [deftest is]]
            [resolver-sim.assurance.held-admission :as admission]
            [resolver-sim.protocols.sew.held-operation-classes :as held-operations]))

(deftest ordinary-sew-held-operations-are-rooted-and-unknown-operations-fail-closed
  (let [operation-resolution (held-operations/rooted-operation-resolution)]
    (is (:valid? operation-resolution))
    (doseq [operation-id [:sew/escrow-principal-deposited
                          :sew/appeal-bond-posted
                          :sew/resolver-yield-accrued
                          :sew/deferred-yield-reserved
                          :sew/yield-accrued]]
      (is (= :ordinary
             (admission/semantic-operation-class operation-id operation-resolution))))
    (is (= :never-overrideable
           (admission/semantic-operation-class :sew/unregistered-held-mutation
                                               operation-resolution)))))
