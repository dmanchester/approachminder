# Scala tooling, code review and quality findings

This file covers the Scala code in `analysis/`. It brings that code's tooling up to the level of `visualization/` (Prettier, ESLint, `npm run check`), runs a formal `/code-review`, and addresses eight quality findings from an earlier advisory review.

That review was done in a Claude Code web session that couldn't compile the code or run its tests. Findings marked **unverified** come from reading the code only.

The review's overall verdict: "solid, above average for a proof of concept" (about B+). Strengths: clear domain modeling with sealed ADTs, invariants enforced at construction, immutable and functional style, good Scaladoc, sound UTM/JTS geometry, and substantial tests. The main gaps are performance at real data volumes (finding 1) and a few invariants the types don't fully enforce (finding 2).

## Recommended order
1. Version bump
2. scalafmt
3. Compiler warnings
4. Scalafix, then `-Werror`
5. `sbt check` alias and `analysis/CLAUDE.md`
6. `/code-review`

Reasons: the warnings fix cheap issues first; fixes from the review then follow the house style and pass `sbt check`; and reviewing mechanical tooling diffs isn't useful.

**Checking for changes in output:** none of the tooling steps should change the analysis's output. `PipelineSpec`, the end-to-end golden-file test, checks this as part of `sbt test`.

**Exception:** if you already suspect a bug in some code, review it before Scalafix's `RemoveUnused` runs, because code that's unused can itself be the bug.

## Tooling

### 1. Bump Scala and sbt
The code is on Scala 2.13.14 and sbt 1.9.6. Scalafix's semanticdb plugin is published for each Scala patch release, so a current 2.13.x is probably required.

- **Open questions:** the exact target versions; whether to update the other dependencies at the same time (`build.sbt` has "TODO Clean up versions" notes).
- **Library upgrades:** only those the tooling needs, or that bring lasting benefits or new practices. Other upgrades, and the move to Scala 3, belong to the *Upgrade Scala and library versions* in the backlog in `ROADMAP.md`.
- **Clean up `build.sbt`'s version comments.** Comments that only record history ("was x.y.z") are clutter. Even "5.x versions also available" adds little, because a review of possible major-version upgrades would turn that up anyway. Remove them.

### 2. Add scalafmt (the Prettier equivalent)
- **Setup:**
  - Add `sbt-scalafmt` in a new `analysis/project/plugins.sbt`.
  - In `analysis/.scalafmt.conf`, set `version` and `runner.dialect = scala213source3`, which matches the build's `-Xsource:3` flag.
  - Set `maxColumn`; 100 was suggested. Many lines are over 200 characters.
- **Commit:** do the first `scalafmtAll` as its own commit, listed in `.git-blame-ignore-revs`.
- **Config:** keep it minimal. Leave import ordering to Scalafix's `OrganizeImports`.

### 3. Stricter compiler warnings
- **Steps:** add `-Xlint` and `-Wunused:all` and fix the warnings. Turn on `-Werror` last.
- **Alternative:** `sbt-tpolecat` manages a strict, version-appropriate set of flags automatically. Hand-maintained flags or `sbt-tpolecat` is still undecided.
- **Before letting `RemoveUnused` delete anything,** read the `-Wunused` warnings yourself.

### 4. Add Scalafix (the ESLint equivalent)
- **Suggested rules:**
  - `RemoveUnused`
  - `OrganizeImports` (with `removeUnused = true`)
  - `DisableSyntax` (`noReturns`, `noNulls`; possibly `noVars` and `noAsInstanceOf`)
  - `LeakingImplicitClassVal`, `NoValInForComprehension`, `RedundantSyntax`
- **Build settings:** needs `semanticdbEnabled := true` and `semanticdbVersion := scalafixSemanticdb.revision`.
- **Note:** `GeographicCalculator` uses `asInstanceOf[Point]`, so a `noAsInstanceOf` ban would need exceptions.
- **Ruled out or optional:** Scalastyle is ruled out as unmaintained. WartRemover is optional and not recommended by default.

### 5. `sbt check` and `sbt prettify`; `analysis/CLAUDE.md`; IntelliJ
- **Aliases:**
  - `addCommandAlias("check", "; scalafmtCheckAll; scalafmtSbtCheck; scalafixAll --check")`
  - `addCommandAlias("prettify", "; scalafmtAll; scalafmtSbt; scalafixAll")`
- **`analysis/CLAUDE.md`:** modeled on `visualization/CLAUDE.md`, requiring `sbt check` and `sbt test` to pass before a change is presented or committed.
- **IntelliJ:** set the Scala formatter to scalafmt (`.idea/codeStyles` is checked in).
- **Open question:** CI. There's none in the repo today.

### 6. Formal `/code-review` of `analysis/`
Review the whole `analysis/` directory, not a diff: about 5,000 lines (about 2,760 main, 2,170 test). `medium` or `high` effort was suggested.

- **Open questions:** the effort level; whether to give the review the findings below as known issues. It may rediscover findings 2–4.

## Quality findings
Suggested priority: finding 1 first, then 2–4, then 5–8 as cleanup.

### Finding 1: quadratic data handling
In Scala 2.13, `Seq` defaults to `List`, so appending, `.last` and indexing take linear time. Inside loops that makes four places quadratic:
- `Input.openSkyFilesToVectors`: `vectors :++ addlVectors`
- `TrajectoryExtraction.partitionByICAO24`: `seqToUpdate :+ element`, plus `ListMap.updated`
- `ReportsPartitioning`: `:+` and `.last` for every report
- `TrajectoryUtils.continuouslyNearingSegments*`: `trajectory.segments(i)` inside loops

This is the biggest practical problem, because `PipelineMain` processes a month of data.

- **Suggested fix:** `Vector` or builders; `groupBy` plus a stable sort in place of the ICAO24 fold.
- **Order:** do this before scaling up the input data. The tests it needed first, on time conflicts and trajectory assembly in `TrajectoryExtractionSpec`, are in place.

### Finding 2: `PolarAngle` equality is inconsistent
- **The problem:** `fromCompassDegrees` normalizes to (−π, π], but `fromRadians` only reduces modulo 2π. So `fromRadians(1.5 * Pi)` and `fromCompassDegrees(180)` describe the same angle but aren't `==`.
- **Impact:** latent, since main code doesn't compare angles with `==`. Still, it's a broken invariant on a core value type.
- **Suggested fix:** normalize the same way in both factories.
- **Test:** a test in `PolarAngleSpec` reproduces this, marked with specs2's `pendingUntilFixed`, so it reports as pending. Once the bug is fixed, it reports a failure until the marker is removed.

### Finding 3: `extractOneForSegment` computes the matching candidate twice (unverified)
- **The problem:** `collectFirst` over a `match` body becomes a `PartialFunction`. `isDefinedAt` and `apply` each evaluate `ApproachAndLanding.newOption`, so it runs twice for the runway that matches. The code also reads as if it could throw a `MatchError`.
- **Suggested fix:** `iterator.flatMap(...).nextOption()`.
- **Test:** none can catch this: `ApproachAndLanding.newOption` is pure, so evaluating it twice gives the same result.

### Finding 4: crash in `TrajectoryUtils.interpolateAtIntervals`
- **The problem:** if floating-point noise puts a target distance just outside [0, 1] on every remaining segment, the recursion eventually calls `.head` on an empty `Seq`. This is rare.
- **Confirmed:** a trajectory that ends exactly 1,000 m from the reference point, with 1,000 m among the distances to interpolate at, can get a relative position of 1.0000000000000002 on its last segment, and crash. Such cases took a targeted search to find.
- **Suggested fix:** a guard.
- **Test:** a test in `TrajectoryUtilsSpec` reproduces this with three such trajectories, marked with `pendingUntilFixed` like finding 2's.

### Finding 5: validation mixes exceptions and `Option`
- **The problem:** `newOption` factories return `Option`, while `BoundedBigDecimals.apply`, `MathUtils.circularMeanAndStdDevDegrees`, `Trajectory.truncateWhere` and the `Airport` constructor throw.
- **To decide:** which convention to standardize on.

### Finding 6: designs heavier than needed
- `Airport#RunwaySurface#Runway` nesting.
- Line segments as bare tuples.
- `BigInt` times where `Long` would do.
- `HasPositionReportIdentifiers` redeclares members it inherits.
- `HasCallsignAndTime`'s `extends HasTime` is questioned by a TODO.

These are refactoring candidates, not bugs. They're easier with tests in place.

### Finding 7: unfinished project structure
- **`PipelineMain`** and **`Pipeline`** live under `src/test`, and `PipelineMain` has hard-coded paths. This overlaps R9 in [ml-recommendations.md](ml-recommendations.md).
- **The `experimental` package** (about 340 lines) sits in `main`. Move it out or delete it?
- **`build.sbt`** has TODOs and the `jai_core` exclude workaround.
- **TODO/FIXME/HACK comments:** 19 across `analysis/`. See [TODO and FIXME comments](#todo-and-fixme-comments) below.

### Finding 8: minor issues in `GeographicCalculator`
- `contains` rebuilds the projected polygon on every call (already marked TODO).
- `geometryFactory` is a `def`, not a `val`.
- `intersection` gives NaN for a zero-length segment.

## TODO and FIXME comments
As of 2027-01-01, there are 19 across `analysis/`, including `build.sbt` and the test code. Each group is handled by:

| Group | Count | Where | Handled by |
|---|---|---|---|
| Build | 4 | `build.sbt`: version cleanup, the `jai_core` hack and its documentation, the resolver's scope | Tooling item 1, the version bump |
| `experimental` | 6 | `AIXM` (2), `AIXMRepository`, `AIXMSpec` (FIXME), `ClusteringSpec` (2) | The *Decide the fate of the `experimental` package* backlog item. |
| Other | 9 | `Input`, `GeographicCalculator` (2), `HasCallsignAndTime`, `ApproachModel`, `MathUtils`, `ReportsPartitioning`, `Output`, `BoundedBigDecimalsSpec` | The cleanup after the `/code-review` |
