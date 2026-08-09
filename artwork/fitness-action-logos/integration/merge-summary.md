# Fitness logo multi-agent merge summary

Mode: `governed` (`change-merger-v2`), because this is a release-bound merge
of generated binaries, movement contracts, Android assets, provenance, and
runtime behavior.

## Sources and boundaries

- Baseline: `4491778` on `feature/issue-63-fitness-logos`.
- Pilot: `wt/issue-63-fitness-logos/pilot`; only `00-barbell-squat` spec,
  prompt, PNG, and audit are accepted. Its one-item `series.json` is temporary.
- Batches: `wt/issue-63-fitness-logos/batch-01` through `batch-11`.
- Batch `NN` may only contribute files named `NN-*` below `specs/`, `prompts/`,
  `images/`, and `audits/`.
- Root owns `batches/`, `series.json`, Android assets/runtime/tests, build tools,
  OpenSpec, notices, and release delivery.

## Merge strategy

Integrate each worker branch without preserving intermediate raw-ID states,
then validate the final tree against deterministic batch mappings. Root rebuilds
the 873-item `series.json`, independently reviews every final PNG, re-stamps
accepted audits as `Codex root`, and only then runs the original fitness-logo
gate and APK asset builder.

Conflicts are classified as:

- Textual: same artifact path changed by root and worker; reject unless the
  final batch mapping proves exact ownership.
- Behavioral: prompt/spec identity or movement semantics disagree; send back
  for contract or render correction.
- Interface: logo ID and historical app exercise ID are conflated; retain the
  separate `id` / `source_exercise_id` mapping.

Validation after each integration wave includes prefix/source coverage,
deterministic prompt rebuild, image/audit SHA identity, original skill package
integrity, and `git diff --check`. Final validation adds all Android, OpenSpec,
policy, preflight, APK, and remote checksum gates.

The pilot final state from `0480e68` was root-reviewed at original resolution,
re-stamped as `Codex root`, and passed the unmodified gate with image SHA-256
`6f7a14c1265e4fcb2eb8c970dbbf065bf90ea886d17fc16d6590d68087c723f3`.
