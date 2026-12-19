# Sew runner extension

This package owns the Sew application runner, CLI assembly, Sew-specific
simulation phases, invariant scenarios, and replay integration. The shared PRF
runner host is consumed from the immutable PRF core revision in `deps.edn`.
Sew model, analysis, research, yield, evidence, and economic adapters are
resolved through the code-free `prf-sew-prf-runtime` composition package.
The PRF claims registry remains consumer-owned integration data; consumers
that enable forensic claim registration must provide it on the classpath.

The package is published on the `cancellation-completion-candidate` review
branch. The cancellation and execution-registry tests passed from an isolated
clone. This does not qualify the complete runner package or external-chain
execution.

## Authoritative cancellation replay

When passed trusted `:cancellation/execution` options, the scenario runner
forwards them to Sew replay and permits only one serial `sew-v1` scenario.
Parallel, multi-entry, and registry-suite requests fail closed. The options
must come from the trusted runner caller; scenario data cannot supply runtime
authority configuration.

Run the cancellation runner boundary tests from this directory with:

```sh
clojure -Srepro -M:test -e "(require 'clojure.test 'resolver-sim.io.scenario-runner-cancellation-test) (let [r (clojure.test/run-tests 'resolver-sim.io.scenario-runner-cancellation-test)] (when (pos? (+ (:fail r) (:error r))) (System/exit 1)))"
```

These checks exercise the simulation runner contract. They do not establish
external-chain custody or independent qualification.

The current package graph exposes cancellation replay. Legacy simulation and
batch entries are registered only when their complete phase implementation
resolves. The extracted graph currently lacks `resolver-sim.sim.adversarial`,
so those entries are not advertised; completing the broader Sew phase-source
extraction remains separate work.
