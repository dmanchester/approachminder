# Strengthen the Scala tests

Strengthen the tests in `analysis/`. There are four parts, done in order. Part (d) is the largest; if it reaches diminishing returns before the tunnel delivery, the rest can be deferred.

## (a) Fix InputSpec and AIXMSpec

Under `sbt test`, neither spec runs any of its examples, because their classes can't be instantiated:

- **InputSpec** (`io`, line 129) calls `getClass.getResource(s"../resources/$filename")`.
- **AIXMSpec** (`experimental`, line 13) calls `getResourceAsStream("resources/APT_AIXM_snippet.xml")`.

These package-relative lookups now return null. The likely cause is the package reorganization in da919a7, but that's unconfirmed. The likely fix is to look the resources up by an absolute classpath path, or to move them.

Fixing these makes `sbt test` pass cleanly: a baseline for everything else.

Once InputSpec runs, add coverage for blank callsigns, which 5a24c00 started reading as no callsign:

- **Through the public API:** a small resource file with one aircraft whose middle report has an all-space callsign. Check that `Input` reads that callsign as `None`, and that `TrajectoryExtraction.openSkyFilesToTrajectories` makes one trajectory, not two. Before 5a24c00, both checks would have failed.
- **Unit tests of `parseCallsign`:** a padded callsign, an all-space one, an empty one, and `None`. It's `private`, so make it `private[io]`.

## (b) End-to-end test of the pipeline

Turn an informal technique into a test. Today, the main method in the test code (`mainmethods/Main.scala`) is run before and after a significant change: OpenSky files go in, a `data.json` comes out, and an unchanged hash suggests nothing broke.

- **Keep the main method,** sharing code with the test where possible. This overlaps R9 in [ml-recommendations.md](ml-recommendations.md) and finding 7 in [scala-tooling-and-quality.md](scala-tooling-and-quality.md): `Main` lives in `src/test` and has hard-coded paths.
- **Cut down the input** so the test runs quickly. Committing a sample of raw OpenSky files to the repo is fine.
- **Assert on more than a hash.** A failure should show *how* the output changed, and an intentional change should be accepted by updating the expected output: a golden-file, or snapshot, test.
- **Timing:** this comes before the version bump and tooling work, so it can confirm that those changes leave the output unchanged.

## (c) Find where tests would add the most value

Claude Code analyzes the main code to identify the highest-value places to add tests, for example complex logic with no tests, code on the pipeline's critical path, and fragile edge cases. Findings 2–4 in [scala-tooling-and-quality.md](scala-tooling-and-quality.md) are candidates.

## (d) Add unit tests

Add unit tests in the style of the existing specs, guided by (c). Include the six "TODO Add tests" comments:

- `Trajectory` (2): `isPossiblyFixedWingPowered`, `drop`
- `TrajectoryExtraction` (3): `positionReportsToTrajectories`, `resolveTimeConflicts`, `openSkyFilesToTrajectories`
- `Runway` (1): `distanceInMetersToThresholdCenter`

Tests on the extraction pipeline should come before the performance fix in finding 1 of [scala-tooling-and-quality.md](scala-tooling-and-quality.md).
