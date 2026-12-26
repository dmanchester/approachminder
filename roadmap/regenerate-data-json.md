# Regenerate `data.json` from raw data

Regenerate `visualization/src/data.json` by running the analysis pipeline on raw OpenSky data, covering the same 2022 time span as the current file. Claude Code does the work.

## Approach

- **Use `unify-data-format`'s code.** On `main`, the Scala output and `data.json` use different formats (review finding #12). On the branch they're identical, so the regenerated file can be compared directly with the current one. This also tests the format unification end to end, which nothing has done yet.
- **Expect differences.** The Scala code has changed since the current file was generated, so the regenerated file won't match exactly. The goal is the closest match the current code allows, with any remaining differences explained.
- **Iterate.** The parameters used to generate the current file are lost, so expect several rounds of adjusting them and comparing the output.

## What's known about the inputs

- **The file that was checked against the models:** the OpenSky file covering the visualized date.
- **The files the models were trained on:** unknown, but probably on this VM. They were likely dated before the visualized date, not long before (data currency), and selected with a wildcard. Shell history or file timestamps on this VM may narrow them down.

## Open questions

- **Where the regenerated file is committed:** on the `unify-data-format` branch before merging, or on `main` after merging? Either way, it goes in its own commit, after the key renames, so that commit's diff shows only data changes.
  - *Recommendation:* commit it on the branch, then merge. If regenerating turns up a problem in the unified format, it can then be fixed before the format reaches `main`.
- **An automated cross-language check** of the format, for example validating Scala-generated output against the TypeScript type `TrajectoryCollectionData`. Not decided. The end-to-end pipeline test in [scala-tests.md](scala-tests.md) covers part of this.
