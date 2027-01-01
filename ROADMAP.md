# Roadmap

This is the to-do list for ApproachMinder. Planned work is ordered by priority; the backlog isn't. It's kept by the project's developer, but it's written so anyone can follow it.

- **Planned work** lists the work that's been planned, in priority order. The top rows are what's being worked on now. When an item is finished, the commit that completes it also removes its row.
- **Backlog** lists work outside the current plan, in no particular order. Some of it is well defined; some is still taking shape. When an item is scheduled, it moves into the table.
- An item that needs a lot of detail links to a file in [`roadmap/`](roadmap/).

## Planned work

**Next milestone:** the visualization with the approach tunnel, using a `data.json` regenerated from raw OpenSky data (the same 2022 time span as now).

| Item | Status | Area | Summary |
|------|--------|------|---------|
| [Scala version bump and tooling](roadmap/scala-tooling-and-quality.md) | Queued | analysis | Latest Scala 2.13.x and sbt, plus only the library upgrades the tooling needs. Then scalafmt, compiler warnings, Scalafix, `-Werror` and `sbt check`. Clear out `build.sbt`'s version-history comments. |
| [Code review of `analysis/`, then TODO cleanup](roadmap/scala-tooling-and-quality.md) | Queued | analysis | Run `/code-review` on `analysis/` and fix what it finds, along with the quality findings. Then resolve the remaining TODOs outside `experimental`. |
| [Address the remaining Scala quality findings](roadmap/scala-tooling-and-quality.md) | Queued | analysis | Findings 1 (quadratic `List` handling in the pipeline), 5, 6 and 8, unless the code review has already covered them. |
| [Export deviation statistics for the tunnel's gates](roadmap/approach-tunnel.md) | Queued | analysis | Output the per-distance deviation statistics that set each gate's size. |
| [Implement the approach tunnel](roadmap/approach-tunnel.md) | Queued | viz | The milestone's delivery: tunnel work items 1–6, implemented fresh rather than merged from the prototype, and new README screenshots. |

Status values: **In progress** · **Next** · **Queued** · **Blocked** (with reason)

## Backlog

_No particular order within each group._

### Smaller items

#### Distinguish human-written from AI-written documentation
The repo has a growing number of Markdown files, mostly written by AI. Make clear which documents are written by a human and which by AI, for example with a note at the top of each file, or a convention based on directory.

- **README.md is entirely human-written** (the developer confirms). Its last commit was on 2026-01-25, almost nine months before the repo's first commit that mentions AI involvement (2026-10-12).

#### Expand the incidents reference
[`docs/approach-incidents.md`](docs/approach-incidents.md) is an AI-compiled list of 19 incidents (too low, wrong surface, wrong airport, unstable approach), with links to overviews and formal reports. The README's three hand-picked incidents are among them.

- **At minimum:** link the README's incidents to this longer list.
- **Beyond that:** find more incidents, and more information on the known ones. In particular, check which ones OpenSky's historical data covers (coverage is sparse before about 2016–2017), so they can serve as real examples for R2. No formal report has been found yet for Emirates 207 at JFK.

#### Approach tunnel: follow-ups after the first delivery
Work items 7–8 in [`roadmap/approach-tunnel.md`](roadmap/approach-tunnel.md): show when an aircraft passes outside a gate, and add a show/hide control. The same file lists minor items too.

#### Decide the fate of the `experimental` package
`experimental` (about 340 lines) sits in the main code. Its parts will likely go different ways. Six of the code's TODOs and FIXMEs are in it or its specs.

- **AIXM** (`AIXM`, `AIXMRepository`; about 230 lines) stays relevant. It parses AIXM, a standard file format for aviation data, and extracts runway geometry: the data that's currently hard-coded for KSFO and KOAK (`src/test/.../testsupport/data/Airports.scala`). Finish it and move it out of `experimental`. It's a candidate source of runway data for work item 5, "Generalize beyond KSFO 28L", in [`roadmap/approach-tunnel.md`](roadmap/approach-tunnel.md), and perhaps of taxiway geometry for R7.
- **Clustering and TrajectoryTree** (about 110 lines) may well be superseded by R6 in *Make the analysis a more rigorous ML solution*. If so, delete them.
- **`ThrowawayAIXMParse`** (about 30 lines, in `experimental` under `src/test`) is a one-off main method. It parses the full FAA AIXM file from a hard-coded path in the developer's home directory and runs `AIXMRepository`'s diagnostic methods (`checkAirportRunwaysThrowaway`, `printAirportDetails`) on every airport. Decide its fate along with AIXM's: delete it, or turn it into a proper tool or test.

#### Cache `GeographicCalculator` results
From [GitHub issue #1](https://github.com/dmanchester/approachminder/issues/1). During typical use, `GeographicCalculator` repeats some calculations, which could probably be cached.

- **Design:** cache at the method level, with a method's parameters together forming the cache key. To keep the caching transparent, the `GeographicCalculator` name would go to a trait holding the existing method signatures. The current class (renamed) and a caching class in front of it would both implement the trait.
- **Which methods:** decide from **profiler data**. Low-level methods such as `toUTMPoint` and `toUTMCoordinate` are obvious candidates, but higher-level ones are an option too.
- **Related:** finding 8 in [`roadmap/scala-tooling-and-quality.md`](roadmap/scala-tooling-and-quality.md) notes that `contains` rebuilds a projected polygon on every call. Finding 1's quadratic list handling is a separate performance problem, worth profiling at the same time.

#### Simplify `PolarAngle` with JTS's `Angle`
`PolarAngle` converts between compass degrees and radians by hand, with a piecewise `match` in each of `fromCompassDegrees` and `fromRadians`. JTS, already a dependency, has `org.locationtech.jts.algorithm.Angle`, whose `normalize` gives (−π, π] (`PolarAngle`'s radians range) and whose `normalizePositive` gives [0, 2π). With them, each conversion becomes one line, because compass degrees and math radians differ only by a reflection and a 90° offset.

- **Keep:** `fromCompassDegrees`'s own degree normalization, which keeps exact values such as 135.1 exact; and `minusAsDegrees`, which needs a signed difference (JTS's `Angle.diff` is unsigned).
- **Output:** the new formulas may differ in the last bit. `minusAsDegrees` feeds the angle standard deviations in the output, so `PipelineSpec`'s exact comparison may need the expected-output file regenerated, after reviewing its diff.

#### Check the `data.json` format across languages
Add an automated check that the analysis's output matches what the visualization expects: for example, validate Scala-generated output against the TypeScript type `TrajectoryCollectionData`. The end-to-end pipeline test, `PipelineSpec`, keeps the analysis's expected output in `analysis/src/test/resources/pipeline/expected-output.json`, which such a check could validate.

#### Upgrade TypeScript and library dependencies
Upgrade the libraries the visualization code (TypeScript) depends on, and TypeScript itself.

- **Minor vs. major:** handle these the same way as in *Upgrade Scala and library versions*: minor upgrades are done once the tests pass, and major upgrades get a read of the docs first.
- **Expected scope:** probably nothing here limits how far the upgrades can go the way the Scala 2.x → 3.x move does. A TypeScript version upgrade is the most significant thing likely.

### Larger efforts, or still taking shape

#### Upgrade Scala and library versions
Upgrade Scala itself and the libraries the Scala code uses, beyond the patch-level bump in *Scala version bump and tooling*.

- **Minor-version upgrades:** upgrade, and call it done if the tests pass.
- **Major-version upgrades:** read the docs first to see what's new.
- **Staging:** there's probably a "best place" to get the libraries to while still on Scala 2.x. Moving to Scala 3.x could open up further library upgrades after that.
- **Open question:** are any of the current libraries incompatible with Scala 3.x?
- **After a play-json 3.x upgrade:** consider diffson (`diffson-play-json`) for `PipelineSpec`'s comparison. It reports differences between JSON documents by path, for example `/12/positions/5/modelFit`, which could replace the test's line-by-line formatting. Its play-json module needs play-json 3.x; the project is on 2.10.

#### Improve the labeling of approaches and landings
The analysis can mislabel takeoff rolls, go-arounds and overflights as landings, and the approach models are trained on those labels. Ideas for fixing this, starting with checking that the aircraft slows down on the runway or is reported on the ground, are in [`roadmap/landing-labeling.md`](roadmap/landing-labeling.md).

- **Restructuring:** move the labeling logic out of `ApproachAndLanding.newOption`, which keeps enforcing the invariants, so that alternative labelers can coexist and be compared.
- **Persistence and review:** save the labels, which are transient today, and build a tool for a human to review them: a table, a 3D view, or both.
- **First data check:** check in the raw OpenSky data whether the on-ground flag is populated. The pipeline may be dropping the reports that have it set.
- **Related:** this expands on part of R8 in *Make the analysis a more rigorous ML solution*. Filtered-out go-arounds could also feed *Show a go-around in the visualization*.

#### Show a go-around in the visualization
Rebuild the visualization around new data that **shows an aircraft abandoning a bad approach**. ApproachMinder should flag the approach as bad some seconds before the pilot starts the go-around.

- **Step 1:** find a go-around in flight data. Most likely this means developing a way to detect likely go-arounds and searching the data with it. A human would then review the candidates; idea 3 in [`roadmap/landing-labeling.md`](roadmap/landing-labeling.md) covers detection and a review tool. Alternatively, a publicized incident might supply the data: OpenSky publishes [incident datasets](https://opensky-network.org/datasets/#incident-data/). There are only a few so far, and none is specific to the approach incidents ApproachMinder cares about.
- **Step 2:** for that go-around, train the model for that runway on historical data from before the go-around's date. Then check that ApproachMinder flags the approach before the go-around begins.
- **Related:** the go-around detector from step 1 also serves R2 and R8 in *Make the analysis a more rigorous ML solution*: R2 uses go-arounds as examples of real deviations, and R8 filters them out of the training data.

#### Make the analysis a more rigorous ML solution
An ML review of the analysis code produced nine recommendations. The details, including a plan for adopting Scott Gaffney's curve clustering, are in [`roadmap/ml-recommendations.md`](roadmap/ml-recommendations.md). None has been chosen yet.

- **R1.** Separate runway association from deviation scoring. Today a fit that deviates badly is discarded as "no runway" rather than alerted on.
- **R2.** Measure performance: detection rate, how far out deviations are detected, false alarms, and runway-association accuracy. Examples of deviations come from synthetic deviations, go-arounds found in the data, and real incidents (see *Expand the incidents reference*).
- **R3.** Tune the hardcoded settings on held-out data.
- **R4.** Probabilistic runway association that accumulates evidence along the flight.
- **R5.** Calibrated alert thresholds, with a requirement that a deviation persist before alerting.
- **R6.** Several approach paths per runway: a mixture model based on Gaffney's work.
- **R7.** Wrong-runway, taxiway and wrong-airport approaches: document the limits, and mitigate partially with hazard targets.
- **R8.** Better inputs: clean labels, more features, a comparison against a discriminative classifier.
- **R9.** Reproducible runs, and moving `Pipeline` and `PipelineMain` out of `src/test`.

Notes:
- **Suggested order** (from the review; not confirmed): R1 and R2, then R3, R5, R4 and R6, then R7 and R8.
- **R1 and R4 change the output format.**
- **R9:** `PipelineMain` and the end-to-end test `PipelineSpec` now share the pipeline's code (`Pipeline`), but all three are still in `src/test`.
