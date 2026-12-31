# Strengthen the Scala tests

Strengthen the tests in `analysis/`. Parts (a) and (b) are done: `sbt test` passes cleanly, and `PipelineSpec` is an end-to-end golden-file test of the pipeline (see its Scaladoc for how to accept an intended change). Part (c), the analysis below, is done too. Part (d) remains.

## (c) Where tests would add the most value

Claude Code read the main code outside `experimental` and the existing specs.

**`PipelineSpec` already runs the whole critical path,** so new tests add little by reaching lines that no test runs. They add value by:
- **Pinning down behavior** before the performance fix in finding 1 of [scala-tooling-and-quality.md](scala-tooling-and-quality.md), so that a change in ordering or deduplication fails fast.
- **Covering edge cases** that the November/December sample data never hits.
- **Pointing at the cause:** when `PipelineSpec` fails, a unit test shows which step broke.

**Untested directly:**
- **`TrajectoryExtraction.resolveTimeConflicts` and `positionReportsToTrajectories`,** both private. Behavior worth pinning down:
  - Because `sortBy` is stable, when reports share a time, the last one in input order wins. In practice, the later file wins.
  - The aircraft category is computed once per ICAO24 address and applied to all of that aircraft's trajectories.
  - Partitions with a single report are silently dropped.
- **`OpenSkyPositionReportAllFields.fromVector`** drops vectors that lack time, longitude, latitude or `geoAltitude`. This bears on the open question in *Improve the labeling of approaches and landings* (in `ROADMAP.md`) of whether the pipeline drops on-ground reports.
- **`TrajectoryTesting.testForBestFits`** has no spec. Its logic: the first position always gets `None`; fits beyond the deviation cutoff are dropped (the cutoff itself is kept); and the threshold distance and horizontal deviation are computed for display.
- **`ApproachModeling.constructModels`:** grouping by runway and reference point, and dropping a group whose mean trajectory has fewer than two positions.
- **`Trajectory.isPossiblyFixedWingPowered`, `Trajectory.drop` and `Runway.distanceInMetersToThresholdCenter`,** which carry "TODO Add tests". `drop`'s other TODO ("Confirm how this method is used") has an answer: its only caller is `ApproachesAndLandingsExtraction.extract`.

**Findings 2–4 of [scala-tooling-and-quality.md](scala-tooling-and-quality.md):**
- **Finding 2 (`PolarAngle` equality) is confirmed** by working through the code: `fromRadians(1.5 * Pi)` gives (180°, 1.5π) and `fromCompassDegrees(180)` gives (180°, −0.5π), so they aren't `==`. A test would fail today.
- **Finding 3 can't be caught by a test:** `ApproachAndLanding.newOption` is pure, so evaluating it twice gives the same result. It's left to the code review.
- **Finding 4 (`interpolateAtIntervals` crash) is plausible but hard to construct:** the last target distance must fall within floating-point noise of the trajectory's final position. A test would fail (crash) today.

**Already well covered:** `ReportsPartitioning` and `partitionByICAO24` (including ordering), `openSkyFilesToVectors` (including ordering), `continuouslyNearingSegments*`, `ApproachAndLanding`, `ApproachModel.testSegment` and `Output`. So the code that finding 1 rewrites is mostly protected already; the gap is the step that resolves time conflicts and assembles trajectories.

## (d) Add unit tests

Add unit tests in the style of the existing specs, in this order. Remove each "TODO Add tests" comment as its tests land. Steps 1–3 are the core; if step 4 reaches diminishing returns before the tunnel delivery, it can be deferred.

1. **Extraction** (before the performance fix in finding 1):
   - Make `resolveTimeConflicts` and `positionReportsToTrajectories` public and test them directly: empty input, duplicate times (the last wins), all reports at one time; several aircraft interleaved, out-of-order times, category rolled up across an aircraft's trajectories, single-report partitions dropped, a split on a time gap.
   - `openSkyFilesToTrajectories`: one case with two files, where the later file wins a time conflict. Likely needs new files in `src/test/resources/io/`.
   - `fromVector`: each required field missing yields `None`.
2. **Critical path:** `TrajectoryTesting.testForBestFits` (using `SFOConstructs.sfoRunway28LApproachModel`) and `ApproachModeling.constructModels`.
3. **The remaining TODOs:** `isPossiblyFixedWingPowered` (`None`, blank, fixed-wing, rotorcraft), `drop` (including `None` when fewer than two positions remain) and `distanceInMetersToThresholdCenter`. Also remove `drop`'s "Confirm how this method is used" TODO.
4. **Findings 2 and 4:** tests that reproduce them. Set a time limit on constructing finding 4's case; if it can't be constructed, record why.

**Testing a private method:** test it through the public API where that's practical. Where it isn't, make the method public and test it directly, as with `partitionByICAO24`, `singleOpenSkyFileToVectors` and `parseCallsign`. Don't use `private[pkg]` (the developer decided against it in part (a)).

**Decided:**
- **Tests that fail today (step 4):** mark them with specs2's `pendingUntilFixed` rather than fixing the bugs in part (d). While a bug remains, its test reports as pending and `sbt test` stays green. Once the quality-findings item fixes it, the test reports a failure until the marker is removed. Only these tests get the marker; the other tests in part (d) record how the code behaves now, so they should pass from the start.
- **No coverage run** (for example, adding scoverage temporarily to check this ranking). With `PipelineSpec` in place, line coverage says little.

**Lower value, not planned:** `ApproachModelsTester`'s tie-break between equally good fits, `GeographicCalculator.intersection` with a zero-length segment (finding 8), and `GeographicCalculator.pointAtAngleAndDistance` (used only by `experimental`).
