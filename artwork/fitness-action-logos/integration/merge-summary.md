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

## Final integration evidence

- The final package contains 873 unique specs, deterministic English prompts,
  PNGs, and SHA-bound audits. Root inspected every accepted PNG at original
  resolution and at true 128px, rejected defects for targeted redraw, and
  stamped every final audit as `Codex root`.
- `build_fitness_logo_series.py --check` proves an exact, deterministic mapping
  between the 873 logo IDs and 873 historical exercise IDs.
- `build_exercise_logo_assets.py --build --replace` atomically replaced the old
  thumbnail directory with exactly 873 reviewed 256x256 lossless WebPs and a
  provenance manifest. A separate post-install `--check` passed all file-set,
  source-hash, asset-hash, monochrome, foreground, contrast, and clean-corner
  invariants.
- The JVM asset test independently binds the same 873 app IDs, series entries,
  manifest rows, source quartet hashes, and installed WebP hashes. The Android
  instrumented test decodes the packaged WebPs and repeats the pixel contract.

## Near-duplicate adjudication

The complete-series dHash scan on the initially integrated source raised ten
advisory pairs and no hard or major finding. Root inspected both original-size
and true-128px contact sheets. One pair was a real semantic collision:
`05-kettlebell-arnold-press` used the same overhead lockout as
`07-one-arm-kettlebell-military-press-to-the-side`. That Arnold render was
rejected and replaced with a shoulder-height, bent-elbow rotation-stage render
(`e97f51ccb2cf8ce1c6c0afeee11f71afe2acfb7a76f9031032436b05b5861d11`),
which passed root review and its exact one-item gate.

The other nine initial advisories were bounded algorithmic false positives:

- `01-ab-roller` / `02-body-up`
- `01-advanced-kettlebell-windmill` / `02-bodyweight-mid-row`
- `01-arm-circles` / `06-lying-hamstring`
- `02-cable-wrist-curl` / `08-quick-leap`
- `04-dynamic-back-stretch` / `05-kettlebell-arnold-press` (the rejected old render)
- `04-dynamic-back-stretch` / `10-standing-dumbbell-reverse-curl`
- `04-dynamic-chest-stretch` / `10-speed-band-overhead-triceps`
- `07-one-handed-hang` / `10-standing-dumbbell-reverse-curl`
- `10-standing-dumbbell-calf-raise` / `10-standing-dumbbell-reverse-curl`

Each pair has visibly different body orientation, joint geometry, equipment, or
contact/load path at both inspected sizes. The canonical preflight reruns the
unmodified complete-series gate after the Arnold correction; an advisory does
not override a documented original-pixel semantic adjudication.

## Delivery evidence

- Canonical PR-context preflight passed from feature commit
  `fdf7a7104e4ced79363b7bb88559acaab37b3ee3`: policy, OpenSpec strict,
  deterministic series, the pinned full logo gate (1,332.25 seconds), installed
  asset gate, JVM tests, and debug APK assembly all returned success.
- The resulting 36,315,655-byte debug APK contains exactly 873
  `assets/exercise_images/*.webp` entries, and its packaged manifest SHA equals
  the source manifest SHA.
- `health-integrator-debug-2026-08-10.apk` was published only to `test-apks`.
  A fresh partial clone fetched remote blob
  `082dea129eea8afcec67b0c1ed9a64457a677d58`; remote and local branch HEAD both
  resolved to `5720be28e9c5a749a381e68d9edd97b8ce27702f`, and both APK byte streams hashed
  to `78e1195493c87a4034df5a1eb500e0a757f11935b58874e71bdb922da28cc5af`.
