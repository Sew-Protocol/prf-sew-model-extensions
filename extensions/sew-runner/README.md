# Sew runner extension

This package owns the Sew application runner, CLI assembly, Sew-specific
simulation phases, invariant scenarios, and replay integration. The shared PRF
runner host is consumed from the immutable PRF core revision in `deps.edn`.
Sew model, analysis, research, yield, and economic adapters are declared in
`deps.edn` as direct local roots of this repository. The code-free
`prf-sew-prf-runtime` aggregate is not used here: it pins git revisions of the
same libraries, which `clojure -Spath` cannot reconcile with the local roots.
The PRF claims registry remains consumer-owned integration data; consumers
that enable forensic claim registration must provide it on the classpath.

The package was extracted from PRF as an unpublished candidate. Its package
tests and clean-clone dependency graph still require qualification against this
exact revision before publication or promotion.
