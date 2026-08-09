# Fitness action logo source package

This package replaces the 873 bundled third-party exercise photographs with
project-generated monochrome action pictograms for issue #63.

The working contract follows `fitness-action-logo-pipeline`:

1. `batches/` assigns every non-pilot exercise to exactly one worker.
2. `specs/` contains one English movement contract per exercise.
3. `prompts/` contains deterministic prompts generated from those contracts.
4. `images/` contains the final 1:1 PNG source reviewed at actual pixels.
5. `audits/` binds the eleven visual checks to the exact PNG SHA-256.
6. Accepted PNGs are converted to the app's 256 px WebP assets; the generated
   asset manifest binds every APK image to its source PNG and contract.

The pipeline's immutable logo ID is deliberately separate from the app's
historical exercise ID. A batch logo uses `NN-<normalized-source-slug>` and
each spec/series item retains the exact app key as `source_exercise_id`. This
keeps every artifact compatible with the original fitness-logo gate without
renaming Android assets or metadata IDs.

`Barbell_Squat` is the pilot and is deliberately excluded from the parallel
batches. Batch rendering must not begin until that pilot passes review.

The images in `style-references/` are style-only references supplied by the
project owner. They define silhouette weight, rounded geometry, black/white
treatment, and whitespace. They are not pose or anatomy templates.
