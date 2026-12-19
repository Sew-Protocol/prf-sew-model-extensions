# Sew Core model and protocol extensions

This public Sew-owned repository contains the Solidity Sew Core behavior
adapter and its yield capability integration, the Sew protocol model,
application adapters, research models, and qualification material extracted
from PRF. The root package exposes the Solidity adapter; model and application
components are available through focused subdirectory packages.

The original Sew Core package and its source history are retained. PRF profiles
now resolve the model and adapter packages from this repository. The PRF
production copies of the Sew model, slash economics, pro-rata application,
slashing evidence, yield integration, and financial lifecycle have been
removed; local PRF directories remain only as integration-test harnesses and
dependency manifests. The Sew domain-reference scenario inputs and expected
outputs are package-owned. PRF retains the shared runner host, Force
Authorization integration, shared scenario catalogue, and Solidity trace
artifacts needed for consumer tests and historical provenance. Sew-specific
runner and CLI assembly are owned by `extensions/sew-runner` and consume the
shared PRF runner host from an immutable Git revision.
The current runner package graph qualifies the cancellation replay entrypoint;
its legacy simulation and batch registry entries remain unavailable until the
remaining Sew phase-source dependencies are extracted.

## Dependencies

Each Sew package pins PRF core to an immutable revision. The cancellation model
and Sew runner use PRF `integration-dev` revision
`efafe02cf10a70aff6bdf1743a7858d6883a5630` for the shared canonical transition
API; other adapters retain their existing pins. Sew package dependencies use
immutable Git subdirectory revisions from this repository; no runtime manifest
depends on a local sibling checkout.

For example, depend on the model package with:

```clojure
org.protocol-robustness/prf-sew-protocol-model
{:git/url "https://github.com/Sew-Protocol/prf-sew-model-extensions.git"
 :git/sha "<immutable Sew commit>"
 :deps/root "packages/sew-protocol-model"}
```

Consumers can add only the Sew adapters their application uses. The package
manifests pin shared sibling dependencies to the same Sew repository revision.
The code-free `extensions/sew-prf-runtime` package composes the full Sew
runtime for PRF runner aliases that need every adapter.

## Layout

- `src/prf/extensions/sew_core_model/` — Sew Core behavior adapter
- `src/resolver_sim/protocols/sew/` — required Sew yield capabilities
- `packages/sew-protocol-model/` — Sew escrow state and economic model
- `extensions/` — Sew-specific yield, lifecycle, allocation, slashing,
  analysis, research, bounty, runner, and reference-validation adapters
- `qualification/sew-domain-reference-v1/` — Sew scenarios and expected
  evidence
- `examples/sew-protocol-fixture.edn` — non-authoritative legacy fixture
- `qualification/sew-aggregate-held-credit-v1/` — Sew-specific portable
  aggregate held-credit contract and fixture

## Qualification

Run the existing Sew Core adapter contract suite from the repository root:

```sh
clojure -Srepro -M:test
```

Run the extracted model and extension suites with:

```sh
scripts/test.sh
```

The package suites and clean dependency resolution are part of its
qualification. Remaining PRF source ownership is documented in
[`docs/extraction-boundary.md`](docs/extraction-boundary.md).
