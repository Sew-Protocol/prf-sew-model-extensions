# Sew protocol model

Status: Sew-owned source candidate. This directory contains the Sew behavioral
model source and package test suite; it is not a released package.

## Qualification in this checkout

From this directory, run the clean-consumer contract suite. It resolves PRF
core from its pinned revision and exercises the public kernel API and escrow
state transitions without local integration sources:

```sh
clojure -Srepro -M:test -m resolver-sim.protocols.sew.consumer-test-runner
```

The broader in-tree model suite also exercises the optional Sew yield and
pro-rata economics adapters and the PRF force-authorisation package used by
held-custody lifecycle fixtures. The latter is pinned as a test-only Git
dependency; the suite uses the local yield integration source only through the
explicitly named `:in-tree-test` alias:

```sh
clojure -Srepro -M:sew-pro-rata-economics:in-tree-test -m resolver-sim.protocols.sew.package-test-runner
```

To exercise the optional Sew pro-rata economics adapter against the pinned
PRF API source, run:

```sh
clojure -Srepro -M:sew-pro-rata-economics:test -e "(require 'resolver-sim.protocols.sew.pro-rata.economics-extension 'clojure.test 'resolver-sim.protocols.sew.economics-test) (let [r (clojure.test/run-tests 'resolver-sim.protocols.sew.economics-test)] (when (pos? (+ (:fail r) (:error r))) (System/exit 1)))"
```

The normal `:test` alias resolves public package dependencies. The broader
`:in-tree-test` suite adds the sibling yield integration source because the
adapter depends on the Sew model. Run the repository-level gate with:

```sh
cd ../..
scripts/test.sh
```

## Cancellation transition candidate

The model candidate adds prospective ordinary party cancellation and
disputed-timeout cancellation through PRF's shared canonical transition store.
These profiles keep their authority rules separate: party commands require
party intent and a scoped permit; timeout cancellation requires signed
protocol-block time and the disputed-escrow guards. Party agreement can be
nonterminal, while timeout cancellation refunds escrow and applies the
resolver-stake and bond consequences.

The new operations are distinct from the historical
`cancellation-operation.v1` and retrospective admission artifacts; those
identities remain unchanged. Focused candidate checks can be run from this
directory with:

```sh
clojure -Srepro -M:in-tree-test -e "(require 'clojure.test 'resolver-sim.cancellation.shared-transition-integration-test 'resolver-sim.cancellation.disputed-timeout-test) (let [r (clojure.test/run-tests 'resolver-sim.cancellation.shared-transition-integration-test 'resolver-sim.cancellation.disputed-timeout-test)] (when (pos? (+ (:fail r) (:error r))) (System/exit 1)))"
```

This is exercised simulation behavior, not independently qualified execution
or external-chain custody. The Sew runner package is included in the published
review candidate `341746989c29d4457c0b5323bf5171ffeee9596e`. Its runner forwards the trusted replay context and rejects
authoritative cancellation when the request is parallel, multi-entry, or uses a
registry-suite entrypoint. The current package graph exposes cancellation
replay; legacy simulation and batch entries remain unavailable while phase-source
extraction is pending. From a fresh clone, the package suite passed 744 tests
and 2,504 assertions, the clean-consumer contract suite passed 58 tests and 140
assertions, the focused cancellation suite passed 8 tests and 37 assertions,
and the runner cancellation/registry checks passed 4 tests and 12 assertions.
External-chain custody and independent qualification remain unproven.

## Extraction status

The runtime manifest pins PRF core revision
`efafe02cf10a70aff6bdf1743a7858d6883a5630` for the canonical transition API
used by the cancellation candidate. The optional
`:sew-pro-rata-economics` alias resolves to the sibling extension package in
this repository. Slash allocation remains unavailable until the consumer
selects that alias and loads
`resolver-sim.protocols.sew.pro-rata.economics-extension`. The model runtime
and clean-consumer contract suite resolve from pinned public dependencies. The
broad integration suite uses the sibling yield adapter source from this Sew
repository.

The aggregate Sew runtime manifest pins this model package to published
candidate revision `fab7e2038e27a50c7fd3e66aaa5899f8604b1dbc`; its clean
consumer resolution was exercised from an isolated clone.

This package is maintained in the `sew-model-extensions` repository alongside
the Sew yield integration that composes it. Keep the clean-consumer suite
independent of that integration; the `:in-tree-test` alias exercises the
combined model and adapter behavior.
