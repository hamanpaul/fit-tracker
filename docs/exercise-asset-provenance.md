# Exercise metadata and generated-logo provenance

Issue #63 separates two independently governed asset classes. The metadata
license is not used as evidence for any exercise image.

## Exercise metadata

- Upstream: `yuhonas/free-exercise-db`
- Immutable revision: `b0eed061e1c832b3ed815fbaa4b45b3cdc14df49`
- Upstream path: [dist/exercises.json](https://github.com/yuhonas/free-exercise-db/blob/b0eed061e1c832b3ed815fbaa4b45b3cdc14df49/dist/exercises.json)
- Local source: `tools/exercises.src.json`
- SHA-256: `d68a817484964095e6af0be2cdcbcc2c2504168d1d190c7d5c725ce52f3ae1f4`
- License basis: [LICENSE.md](https://github.com/yuhonas/free-exercise-db/blob/b0eed061e1c832b3ed815fbaa4b45b3cdc14df49/LICENSE.md) at the same revision declares The Unlicense
- License SHA-256: `6b0382b16279f26ff69014300541967a356a666eb0b91b422f6862f6b7dad17e`

The local source bytes match the upstream file at that exact revision. The
upstream `images` fields remain metadata for compatibility, but this project
does not fetch, package, render, or redistribute the referenced photographs.

## Generated fitness logos

- Asset kind: `project-generated-monochrome-fitness-pictogram`
- Count: one logo for each of the 873 metadata IDs
- Inputs: exercise name, equipment, and textual instructions; no third-party
  exercise photographs are image-generation inputs
- Style inputs: seven project-owner-supplied PNGs under
  `artwork/fitness-action-logos/style-references/`, each checksum-recorded and
  used for visual style only
- Renderer: OpenAI built-in `image_gen`
- Review: one movement contract, deterministic English prompt, final PNG, and
  SHA-bound actual-pixel audit per action
- APK conversion: deterministic 256×256 lossless WebP build, with the output
  and all source artifact hashes in `app/src/main/assets/exercise_logo_manifest.json`

Run both gates before packaging:

```bash
python3 tools/run_fitness_logo_gate.py --project artwork/fitness-action-logos
python3 tools/build_exercise_logo_assets.py --check
```

The executable pixel checks prove format, coverage, monochrome treatment,
contrast, and checksum integrity. Exercise identity and anatomy remain a visual
review responsibility and are recorded in each actual-pixel audit.
