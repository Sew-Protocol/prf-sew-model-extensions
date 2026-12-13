(ns resolver-sim.protocols.sew.registry-test
  (:require [clojure.test :refer [deftest is testing]]
            [resolver-sim.evidence.capture :as capture]
            [resolver-sim.protocols.sew.registry :as registry]))

(deftest slash-resolver-stake-consumes-delegated-senior-coverage
  (testing "a delegated slash consumes senior coverage and records insurance"
    (let [world {:resolver-stakes {"junior" 1000}
                 :resolver-senior {"junior" "senior"}
                 :senior-bonds {"senior" {:coverage-max 1000
                                          :reserved-coverage 800}}
                 :bond-distribution {}
                 :params {:insurance-cut-bps 5000
                          :protocol-retained-bps 3000}}
          world'
          (with-redefs [capture/capture-event-evidence!
                        (fn [& _] {:evidence/hash "sha256:test-slash"})]
            (:world (registry/slash-resolver-stake world "junior" 600)))]
      (is (= 200 (get-in world' [:senior-bonds "senior" :reserved-coverage]))
          "the slash must debit the delegated senior coverage pool")
      (is (= 1000 (get-in world' [:resolver-stakes "junior"]))
          "coverage absorbs the slash before resolver stake")
      (is (= 300 (get-in world' [:bond-distribution :insurance]))
          "the configured insurance share must be recorded")
      (is (= 180 (get-in world' [:bond-distribution :protocol]))
          "the configured protocol share must be recorded")
      (is (= 600 (get-in world' [:resolver-slash-total "junior"]))
          "the full slash remains accounted for"))))

(deftest resolver-stake-registry-consumes-shared-staking-kernel
  (testing "Sew registration, top-up and withdrawal project the shared position"
    (let [world (-> {}
                    (registry/register-stake "resolver-a" 1000)
                    (registry/register-stake "resolver-a" 250))
          position (get-in world [:sew/staking-positions "resolver-a"])
          result (registry/withdraw-stake world "resolver-a" 400)
          next-world (:world result)
          next-position (get-in next-world [:sew/staking-positions "resolver-a"])]
      (is (= 1250 (:stake/amount position)))
      (is (= 1250 (registry/get-stake world "resolver-a")))
      (is (= 850 (registry/get-stake next-world "resolver-a")))
      (is (= 850 (:stake/amount next-position)))
      (is (= 2 (count (:position/operations position))))
      (is (= 3 (count (:position/operations next-position)))))))

(deftest resolver-slashing-settles-through-shared-staking-kernel
  (testing "Sew slash accounting and the kernel position remain aligned"
    (let [world (registry/register-stake {} "resolver-b" 1000)
          result (registry/slash-resolver-stake world "resolver-b" 250)
          next-world (:world result)
          position (get-in next-world [:sew/staking-positions "resolver-b"])]
      (is (= 250 (:total-slashed result)))
      (is (= 750 (registry/get-stake next-world "resolver-b")))
      (is (= 750 (:stake/amount position)))
      (is (= 250 (:stake/slashed-total position)))
      (is (= 3 (count (:position/operations position)))))))

(deftest resolver-can-restake-after-position-is-fully-slashed
  (let [world (registry/register-stake {} "resolver-c" 100)
        slashed (:world (registry/slash-resolver-stake world "resolver-c" 100))
        restaked (registry/register-stake slashed "resolver-c" 50)
        old-position (first (get-in restaked [:sew/staking-position-history "resolver-c"]))
        new-position (get-in restaked [:sew/staking-positions "resolver-c"])]
    (is (= :closed (:position/status old-position)))
    (is (= 0 (:stake/amount old-position)))
    (is (= :active (:position/status new-position)))
    (is (= 50 (:stake/amount new-position)))
    (is (= 1 (get-in restaked [:sew/staking-generation "resolver-c"])))
    (is (not= (:position/id old-position) (:position/id new-position)))))
