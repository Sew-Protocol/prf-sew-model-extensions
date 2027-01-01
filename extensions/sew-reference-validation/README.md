# Sew reference validation adapter

This candidate supplies Sew replay, invariant-checker, and trace-export
capabilities to PRF's generic reference-validation harness. It also owns the
projection and trace-export implementations needed by the Sew scenarios.

The runtime pins PRF core, the Sew model, and yield integration to immutable
Git revisions. A clean `clojure -Srepro -P` resolves the published dependency
revisions. This package owns the Sew protocol scenario catalog at
`resources/sew/scenarios/catalog.edn` and scenario inputs under
`resources/evaluation/scenarios`, as well as the canonical
qualification suite under `qualification/sew-domain-reference-v1`.

The five domain-reference scenario inputs remain under `resources/scenarios/edn`
for the reference-validation runner. The broader Sew scenario corpus is
packaged under `resources/evaluation/scenarios` and
`resources/data/fixtures/scenarios`, so PRF's scenario loader can resolve its
logical paths from the classpath when this package is selected. Standalone
yield-provider workloads and Force Authorization scenarios remain in PRF.

The former PRF-to-Solidity byte mappings are preserved in
`qualification/sew-domain-reference-v1/solidity-trace-history.edn`. The
current expected CDRS outputs have different hashes from those historical
Solidity fixtures, so the file records history only; current differential
equivalence still needs to be requalified.

Run the extracted domain-reference suite from the repository root:

```sh
qualification/sew-domain-reference-v1/scripts/run.sh
qualification/sew-domain-reference-v1/scripts/verify.sh
```

The Sew test runner source and Sew-specific soak/performance tools are also
owned here. From a PRF checkout, run the soak tools with:

```sh
bash extensions/sew-reference-validation/tools/soak_sew_parallel.sh
bash extensions/sew-reference-validation/tools/measure_sew_perf.sh
```

They use the PRF checkout as their working tree (`PRF_ROOT` may override it).

The CDRS trace schema and its structural/semantic validator adapter are
packaged under `resources/conformance/trace-fixtures` and
`src/resolver_sim/trace/conformance`. They register with the generic PRF
conformance validation API only when this extension is on the classpath. Their
focused validator test is included in the extension test runner.

The Python forensic validator is an optional protocol plugin. To run PRF's
generic forensic validator with this package's Sew semantics, set
`PRF_FORENSIC_VALIDATOR_PATH` to `tools/forensic/validate_sew.py` in this
package checkout before invoking PRF's `forensic:validate` task.

The PRF repository keeps the generic validation harness and catalog entries
for PRF-owned or generic workloads. Sew scenario definitions and their catalog
records are maintained here.
