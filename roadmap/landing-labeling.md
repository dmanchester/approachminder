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

### Open questions

- **Is crossing the threshold an invariant or a labeling rule?** Today it's required, so a landing whose reports stop short of the threshold can't be represented. DAL1152 in idea 1 is an example: its last report is 264 m before it. If crossing stays an invariant, no labeler can include such landings. If it becomes a labeling rule, the crossing fields have to become optional or move elsewhere.
- **What are labelers evaluated against?** Comparing them with each other shows where they disagree, not which is right. That takes a hand-checked sample, as in idea 1's next steps. The disagreements are a good place to draw it from.
