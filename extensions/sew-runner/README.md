# Sew runner extension

This package owns the Sew application runner, CLI assembly, Sew-specific
simulation phases, invariant scenarios, and replay integration. The shared PRF
runner host is consumed from the immutable PRF core revision in `deps.edn`.
Sew model, analysis, research, yield, evidence, and economic adapters are
resolved through the code-free `prf-sew-prf-runtime` composition package.
The PRF claims registry remains consumer-owned integration data; consumers
that enable forensic claim registration must provide it on the classpath.

The package was extracted from PRF as an unpublished candidate. Its package
tests and clean-clone dependency graph still require qualification against this
exact revision before publication or promotion.
