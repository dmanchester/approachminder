# Improve the labeling of approaches and landings

The analysis labels parts of OpenSky trajectories as approaches and landings, then trains the approach models on them. This file collects ideas for making those labels more reliable. It doesn't affect the approach tunnel milestone.

It expands on the "Clean the training labels" part of R8 in [ml-recommendations.md](ml-recommendations.md).

## The known weaknesses

A trajectory is labeled as a landing when one of its segments crosses a runway's threshold inbound and ends on the runway surface. The check is two-dimensional: it ignores altitude and speed. The documentation of `ApproachAndLanding.newOption` lists three cases that can be mislabeled, and says to filter them out separately. Nothing does so yet.

- An aircraft crosses the threshold at the start of its takeoff roll.
- An aircraft goes around over the runway.
- An aircraft overflies the runway at altitude.

## Idea 1: check that the aircraft slows down, or is on the ground

From the developer:

- **Speed:** an aircraft that lands should leave the runway's rectangle much slower than it entered.
- **On-ground flag:** a more obvious check, if OpenSky populates the flag. The developer's recollection is that it typically doesn't; confirm.

### What the current `data.json` shows

`visualization/src/data.json` has 2,228 positions over about 7 minutes (2022-12-06, 18:49–18:56 UTC). This is a small sample, and it's pipeline output, not raw data.

- **Velocity is there:** every position has a value.
- **The on-ground flag is never true,** even for SKW4081 while it slows to 26 m/s on Oakland's runway 30. This doesn't settle whether OpenSky populates it. `OpenSkyPositionReportAllFields.fromVector` drops every report without a geometric altitude, and ADS-B position messages sent on the ground don't include altitude. The pipeline may be discarding the very reports that have the flag set.
- **Slowing down is visible at Oakland, but not always.** Speeds are in m/s, at the last report before runway 30's threshold and at the trajectory's last report:

  | Flight | Before threshold | Last report | Last report's distance past threshold |
  |---|---|---|---|
  | SKW4081 | 67 | 26 | 1,694 m |
  | FDX3809 | 79 | 54 | 1,556 m |
  | SWA1972 | 76 | 56 | 1,087 m |
  | SWA3415 | 67 | 68 | 880 m |

- **It isn't visible at San Francisco.** The three arrivals on 28L stop reporting before or just past the threshold, still at approach speed: DAL1152 264 m before it, ANZ8 at it, and UAL424 453 m past it.

### What this means for the design

- **Compare with the last report on the runway, not the exit.** Trajectories often end before the aircraft leaves the runway.
- **Treat "didn't slow down" and "can't tell" differently.** Requiring a slowdown would reject real landings with too few reports on the runway, and could remove most of San Francisco's.
- **What a speed check would catch:** in principle all three cases, since none involves slowing down on the runway. A takeoff roll should show the opposite, a low speed that increases.
- **A complementary check: altitude at the threshold.** `ApproachAndLanding` already has it (`crossingPointInterpolated`). It needs no reports beyond the crossing, so it works where the speed check can't. It would catch overflights at altitude, but not takeoff rolls or low go-arounds.

### Next steps

1. In the raw OpenSky files, count how often `onGround` is true, and how many of those reports lack `geoAltitude`. Count how often `velocity` is missing, too.
2. If on-ground reports are being dropped, decide whether to keep them for labeling. They would need a substitute for the missing altitude.
3. Choose the checks and their thresholds, then hand-check a sample of accepted and rejected landings.

## Idea 2: separate the labeling logic from the invariants

From the developer: `ApproachAndLanding.newOption` holds the labeling logic, and also enforces invariants that code using `ApproachAndLanding` relies on. That has worked well, but exploring alternatives calls for a split:

- **Labeling logic moves out,** so that several implementations can coexist and be evaluated against each other.
- **Invariant enforcement stays in.**

This would come before trying the checks in idea 1, which would then be the first alternative labelers.

### What the code shows

- **The invariants are really enforced.** The constructor is private, and `build.sbt`'s `case-apply-copy-access` setting makes the generated `apply` and `copy` private too. `newOption` is the only way in.
- **Little of what's guaranteed is used downstream.** `ApproachModeling.constructModels` uses only the runway and the trajectory, and relies on the trajectory continuously nearing the reference point. `ContinuouslyNearingTrajectory` enforces that itself. `ApproachesAndLandingsExtraction.extract` uses the number of segments after the crossing. In the main code, nothing outside the class reads the interpolated crossing point.
- **Some labeling logic is already outside `newOption`.** `extract` decides which segments to try, takes the first runway that matches, and never uses a position in two landings.

### Possible design (suggested, not decided)

- **A labeler takes a whole trajectory and the runways, and returns `ApproachAndLanding` instances.** That is `extract`'s current signature, so today's logic becomes the baseline implementation. A labeler that sees the whole trajectory can also use reports that `ApproachAndLanding` cuts off, such as those after the aircraft leaves the runway.
- **`newOption` keeps validating and constructing.** A labeler proposes a landing; `newOption` still returns `None` if the proposal breaks an invariant.
- **Speed and on-ground checks need a more specific position type.** `extract` and `newOption` accept any `HasLongLatAlt`, which has neither field.

### Decided

- **Crossing the threshold inbound is required.** A trajectory must cross a runway's threshold in the inbound direction to be a candidate `ApproachAndLanding` (the developer's decision). Landings whose reports stop short of the threshold are therefore out of scope for every labeler. DAL1152 in idea 1 is an example: its last report is 264 m before it.

### Open questions

- **What are labelers evaluated against?** Comparing them with each other shows where they disagree, not which is right. That takes a hand-checked sample, as in idea 1's next steps. The disagreements are a good place to draw it from.

## Idea 3: persist the labels, and build a tool for reviewing them

From the developer, except where marked as a suggestion.

### Persist the labels

The labels are transient today: `Pipeline` extracts them, logs how many there are, and passes them straight to `constructModels`. Persisting them would allow human review, among other things.

Suggestions:

- **Store enough to find and explain each label:** the aircraft, callsign, runway, crossing time, and which labeler produced it.
- **Store a reviewer's verdicts separately from the labels,** keyed by aircraft, runway and crossing time. They then survive a re-run, and can score any labeler. This is the hand-checked sample that idea 2 needs.

### Review needs software

A human can't meaningfully review a large volume of trajectory JSON. Two options:

- **A table,** with values such as height at the threshold crossing, speed entering the runway's rectangle, and speed leaving it. As idea 1 found, the last report on the runway often has to stand in for the exit.
- **A 3D view.** It makes positions relatable in a way a table can't, but other data is harder to show. Coloring trajectory segments by speed is one possibility.

Suggestion: these work well together. The table is for sorting and spotting outliers, and selecting a row shows that trajectory in 3D. The table alone is a cheap first step: a CSV file opened in a spreadsheet needs no new user interface.

### Finding go-arounds

This is where a 3D view would be most valuable. It's also step 1 of *Show a go-around in the visualization* in the [roadmap](../ROADMAP.md).

- **First pass, automated.** For go-arounds that end in a landing on the originally intended runway, look for trajectories that cross the vertical plane of a threshold twice in fairly close succession. Circling aircraft have to be screened out somehow.
- **Second pass, human.** Almost certainly needed.

Suggestions for the first pass:

- **Start with what `extract` already returns.** It can produce several landings from one trajectory, so a trajectory with two or more at the same airport is a candidate. This also covers landing on a different runway the second time. It misses go-arounds that don't pass over the runway surface.
- **To screen out circling aircraft,** look at the altitude profile: a go-around descends toward the threshold, then climbs away. Training flights doing repeated circuits show the same pattern, so aircraft category or the number of repetitions may be needed as well.

### Reusing the visualization's code

The review tool could probably reuse code from the main visualization. The developer is torn about how:

- **Make parts of the visualization configurable.** The concern is adding dials and knobs to production code for non-production uses.
- **Fork it.** The concern is maintenance.

Suggestion, a third option: **a second app that shares modules with the first.** It would live in the same `visualization/` project, with its own HTML page and top-level component, and import the shared code. Production code gains no switches, and nothing is duplicated.

- **Already separate enough to share:** `src/model/`, `src/utils/`, and probably parts of `AircraftTable.svelte`.
- **Would need extracting first:** the viewer setup and aircraft tracking in `App.svelte`. `App.svelte` also imports `data.json` directly, so the review tool would load its own data.
- **Keep it out of the production build.** Vite builds only `index.html` by default, so a second page is served in development but not shipped.
- **Rule of thumb:** if sharing a piece would require a review-only option in it, write a separate version of that piece for the tool.

### Open questions

- Is a table enough to start with, or is the 3D view needed from the beginning?
- What file format should the labels and verdicts use?
- Which reuse approach?
