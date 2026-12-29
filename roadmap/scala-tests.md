# Strengthen the Scala tests

Strengthen the tests in `analysis/`. Two parts remain, done in order. Part (d) is the largest; if it reaches diminishing returns before the tunnel delivery, the rest can be deferred.

Parts (a) and (b) are done. `sbt test` passes cleanly, and `PipelineSpec` is an end-to-end golden-file test of the pipeline (see its Scaladoc for how to accept an intended change).

## (c) Find where tests would add the most value

Claude Code analyzes the main code to identify the highest-value places to add tests, for example complex logic with no tests, code on the pipeline's critical path, and fragile edge cases. Findings 2–4 in [scala-tooling-and-quality.md](scala-tooling-and-quality.md) are candidates.

## (d) Add unit tests

Add unit tests in the style of the existing specs, guided by (c). Include the six "TODO Add tests" comments:

- `Trajectory` (2): `isPossiblyFixedWingPowered`, `drop`
- `TrajectoryExtraction` (3): `positionReportsToTrajectories`, `resolveTimeConflicts`, `openSkyFilesToTrajectories`
- `Runway` (1): `distanceInMetersToThresholdCenter`

**Testing a private method:** test it through the public API where that's practical. Where it isn't, make the method public and test it directly, as with `partitionByICAO24`, `singleOpenSkyFileToVectors` and `parseCallsign`. Don't use `private[pkg]` (the developer decided against it in part (a)). `resolveTimeConflicts` and `positionReportsToTrajectories` are both private today.

Tests on the extraction pipeline should come before the performance fix in finding 1 of [scala-tooling-and-quality.md](scala-tooling-and-quality.md).
