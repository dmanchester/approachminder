# Approach Modeling as Machine Learning: Analysis and Recommendations

*Written December 18, 2026 and revised December 19, 2026, from a review of `analysis/` at commit `81034c6` (plus uncommitted work on unifying the data format) and of the top-level `README.md`.*

## Purpose and scope

ApproachMinder's goal (see `README.md`) is to **detect incorrectly flown approaches in real time** from ADS-B data, such as:
- Asiana 214, which descended too low.
- Air Canada 759, which lined up with a taxiway.
- The Airhub flight at Paris CDG, which descended too low because of a mis-set altimeter.

The README describes three steps:
1. Extract approaches and landings from historical data.
2. Train a statistical model for each runway.
3. Monitor live traffic: infer which runway each aircraft is approaching, measure how far it deviates from that runway's model, and alert when the deviation is excessive.

So the main task is **detecting deviations and alerting on them (anomaly detection)**. Inferring the runway is a supporting task.

This document:
- explains how the analysis code (`analysis/`) carries out steps 1–3,
- assesses whether it is machine learning (ML) and which ML techniques it uses,
- identifies its gaps relative to the goal, and
- recommends improvements in priority order, including how Scott Gaffney's work on curve clustering applies.

The visualization (`visualization/`) only displays the analysis output, so it is out of scope except where the output format changes.

The document is meant both for people reading it and for future coding sessions that act on it. Paths are relative to the repository root. Class and method names were correct as of the commit above; check that they still exist before relying on them.

---

## 1. How the pipeline works

The entry point is `analysis/src/test/scala/com/dmanchester/approachminder/PipelineMain.scala`, which runs `Pipeline`. Its parameters are fixed in the code:

| Parameter | Value |
|---|---|
| Training files | `all--2022-11-*.json` (November 2022, OpenSky) |
| Test files | `all--2022-12-0*.json` (December 1–9, 2022) |
| `timeGapSecsForPartitioning` | 300 |
| `approachModelIntervalLengthInMeters` | 100 |
| `maxThresholdDistanceInMeters` | 15,000 |
| `maxNormalizedEuclideanDistance` | 5.0 |
| Runways | All runways at SFO and OAK. Each runway's reference point is the center of the opposite threshold. |

Altitude is OpenSky's **geometric (GNSS-based) altitude** (`OpenSkyPositionReport` maps `geoAltitude` to `altitudeMeters`), not barometric altitude.

### Training

1. **Extract trajectories.** `io/TrajectoryExtraction` and `trajectories/ReportsPartitioning` group OpenSky position reports by aircraft. They start a new trajectory wherever there is a gap of more than 300 s. `Trajectory.isPossiblyFixedWingPowered` drops aircraft whose category says they are not powered fixed-wing aircraft.
2. **Label landings with rules.** `modeling/ApproachesAndLandingsExtraction.extract` and `ApproachAndLanding.newOption` look for a segment that crosses a runway threshold in the inbound direction. They cut the trajectory off once it leaves the runway surface, then keep the longest stretch that keeps getting closer to the reference point (`trajectories/ContinuouslyNearingTrajectory`). Each stretch becomes a training example labeled with that runway.
3. **Convert to features.** `TrajectoryUtils.interpolateAtIntervals` resamples each example every 100 m of distance from the reference point. At each step it records two numbers (`AngleAndAltitude`): the angle as seen from the reference point, and the altitude. Indexing by distance instead of time lines up flights that move at different speeds.
4. **Fit one model per runway.** `modeling/ApproachModeling.constructModels` groups the examples by runway and reference point. At each 100 m step it computes:
   - the average angle and its standard deviation (`MathUtils.circularMeanAndStdDevDegrees`, a circular mean, since angles wrap around), and
   - the average altitude and its standard deviation (Apache Commons Math `StatUtils`).

   The result is an `ApproachModel`: an average path (`Map[BigDecimal, MeanAngleAndAltitude]`) with a spread at each point along it.

### Testing

5. **Score each segment.** For each segment of a test trajectory, `ApproachModel.testSegment` interpolates the aircraft's position at the nearest model distance at or below its current distance. `MeanAngleAndAltitude.calculateDeviation` gives how far the angle and altitude are from the model's averages, measured in standard deviations (z-scores). `DeviationFromMean.normalizedEuclideanDistance` combines them into one score, √(z_angle² + z_alt²).
6. **Pick the best runway or none.** `ApproachModelsTester.testForBestFit` scores the segment against every runway whose threshold is within 15 km and keeps the runway with the lowest score. `TrajectoryTesting.testForBestFits` throws away fits that score above 5.0. The results are written as JSON (`io/Output`) for `visualization/`.

Each segment is scored on its own; nothing is carried over from one segment of a flight to the next.

### Experimental (not called from `Pipeline`)

- `experimental/Clustering.scala` wraps Apache Commons Math's `DBSCANClusterer`. It uses a custom 3-D distance that combines horizontal distance with altitude difference. Only `ClusteringSpec` calls it.
- `experimental/TrajectoryTree.scala` is a stub. Its comments describe replacing the single average path per runway with several clustered positions at each distance. This is the README's planned support for "sub-approaches", such as the two paths that join at waypoint CEPIN for SFO runway 28R.

---

## 2. Is this machine learning?

**Yes, in the broad, classical sense, though it is a simple and mostly hand-engineered example.**

- **Why it counts:** the model parameters (the averages and spreads) are learned from data rather than written by hand. They are fitted on one set of data and used to make predictions about new data, and the code keeps those two sets separate by date.
- **Why it is modest:**
  - "Training" is a single pass of summary statistics, with no iterative optimization.
  - The training labels come from geometry rules, not human annotation.
  - The input features are designed by hand.
  - No performance metric is ever computed.

  Someone with a strict definition might call it "statistical pattern recognition" rather than ML, but that field is traditionally counted as part of ML.

## 3. ML techniques in use

| Technique | Where it appears |
|---|---|
| Labels generated by rules (weak supervision) | Geometry rules in `ApproachAndLanding.newOption` (inbound threshold crossing, ends on the runway surface, keeps getting closer to the reference point) |
| Hand-designed features | Angle and altitude relative to a reference point, resampled by distance (`interpolateAtIntervals`) |
| One Gaussian model per runway, per distance step | Average and standard deviation per 100 m step in `ApproachModeling`. Angle and altitude are treated as independent, and so are the steps. |
| Circular statistics | `MathUtils.circularMeanAndStdDevDegrees`: a circular mean, with an ordinary standard deviation around it (the reason is explained in the code's comments) |
| Distance-based scoring | `DeviationFromMean.normalizedEuclideanDistance`, a Mahalanobis distance that assumes angle and altitude are uncorrelated |
| Nearest-class-mean classifier | `ApproachModelsTester.testForBestFit` picks the lowest score. This is close to Gaussian naive Bayes without class priors. |
| Rejecting poor matches | The 5.0 cutoff in `TrajectoryTesting` lets the classifier answer "no runway" |
| Train/test split by date | November data for training, December 1–9 for testing. No metrics are computed. |
| Unsupervised clustering (experimental) | DBSCAN in `experimental/Clustering.scala`, not yet used by the pipeline |

---

## 4. Gaps relative to the goal

### 4.1 The cutoff throws away the cases worth alerting on

The same score does two jobs: it chooses the runway, and it rejects anything that matches no runway (score above 5.0). Because of the rejection, **an aircraft that deviates badly gets no runway rather than an alert**. Asiana 214's late, low descent would probably score far above 5 near the threshold, so the aircraft would drop out of the results at exactly the moment it should be flagged. This is the most important structural issue for the goal.

The two jobs need to be separated:
- **Association:** which runway is this aircraft approaching? Answer it from evidence accumulated over the flight.
- **Deviation:** given that association, how far off is the aircraft? This is the number to alert on.

### 4.2 No measurement

Nothing measures how well the system works: not runway-prediction accuracy, not how many deviations it detects, not how many false alarms it raises. Without those numbers, no improvement can be shown to help.

### 4.3 The best-fit choice hides wrong-runway approaches

Because the code picks the runway the aircraft fits best, **a well-flown approach to the wrong runway looks normal**: an aircraft cleared for 28R that flies a perfect approach to 28L fits 28L's model well. Without clearance data, this is a fundamental limit. Lining up with a taxiway (AC759) is similar: the aircraft may be assigned to the nearest runway with a moderate deviation, and that runway's spread near the threshold determines whether the deviation stands out.

### 4.4 A single average path per runway weakens detection

When a runway has several approach paths that later merge (the README's CEPIN example), one average path lies between them, where few aircraft fly. The spread is inflated, so a real deviation scores fewer standard deviations and is less likely to be detected. Supporting several paths per runway therefore improves **detection**, not just classification.

### 4.5 The Gaussian assumption understates extreme values

The alert threshold is a number of standard deviations, which assumes deviations follow a bell curve. Real deviations probably include more extreme values than a bell curve predicts, which leads to more false alarms than expected. There is also no requirement that a deviation persist, so a single noisy ADS-B point can produce a high score. The README's incidents involved deviations sustained over time, not momentary ones.

### 4.6 Scoring ignores the spread term

Choosing the runway with the lowest score is not a true maximum-likelihood choice. The score leaves out the log σ term that penalizes a wide spread, so a model built from very spread-out training data will tend to score well against unusual trajectories.

### Strength: geometric altitude

Using GNSS-based altitude is the right choice. It doesn't vary with each day's air pressure, so the training data is less noisy. It would also expose a mis-set altimeter like the Airhub incident, where the aircraft was truly low even though the crew's instruments didn't show it.

---

## 5. Recommendations

They are in priority order. R1 fixes the structural problem in 4.1, and R2 provides the measurements every later change needs.

### R1. Separate runway association from deviation scoring

- Stop discarding fits that score high. Keep a per-flight association: once a flight has been associated with a runway (for example, its score stayed under the cutoff for N consecutive segments), keep computing its deviation from that runway's model however large it becomes. End the association when the flight lands, leaves the model's range, or clearly heads somewhere else.
- This simple version (a threshold plus hysteresis) can be implemented before R4, which later replaces it with probabilities.
- The output needs a field showing that a fit came from an ongoing association rather than a fresh best fit, so the visualization can distinguish "deviating" from "no runway".
- **Done when:** a synthetic Asiana-like descent (see R2) stays associated with its runway all the way to the threshold, with its deviation reported.

### R2. Measure anomaly detection, with runway accuracy alongside

- **Main metrics:**
  - The rate at which deviations are detected, and how far from the threshold they're first detected.
  - **False alarms per 1,000 normal approaches.** Too many and nobody will trust the alerts.
- **Sources of positive (deviating) examples**, since real incidents are rare:
  - **Synthetic deviations:** add altitude or lateral offsets to real, normal approaches from the test period. Examples: a gradual descent below the path, or a lateral shift equal to the distance from a runway to its parallel taxiway. These provide labeled positives in any quantity, and let you plot detection rate against deviation size and distance from the threshold.
  - **Go-arounds and unstable approaches** found in the historical data: imperfect stand-ins, but real.
  - **Documented incidents,** if OpenSky has data for them. AC759 (SFO, July 2017) may be covered.
- **Runway association metrics:**
  - Run `ApproachesAndLandingsExtraction.extract` on the test trajectories to get the runway each flight actually landed on.
  - Report association accuracy at 15, 10, 5 and 2 km from the threshold, and the lead time: how far out the association becomes correct and stays correct.
  - Compare against a baseline: "the nearest runway whose heading roughly matches the aircraft's track."
- **Report variation:** evaluate over several time windows, since runway configuration changes with weather and season.
- **Done when:** a single command prints these metrics for the current model and the baseline.

### R3. Tune settings on held-out data

- The values fixed in `PipelineMain` and `Pipeline.RunParams` (100 m, 5.0, 15 km, 300 s), and any new ones such as the alert threshold and the persistence settings, are hyperparameters.
- Split the data by time into training, validation and test periods. Tune on validation only, using rolling-origin cross-validation (train on earlier data, validate on the period right after). Use the test period once, for the final numbers.

### R4. Make runway association probabilistic and accumulate evidence

- **Score by likelihood.** Rank runways by Gaussian log-likelihood, including the −log σ terms, instead of by `normalizedEuclideanDistance`. This fixes 4.6.
- **Add class priors.** Weight each runway by how often it is used, ideally depending on wind, time of day, or the runways currently in use (see R7).
- **Accumulate evidence along the flight.** Add up log-likelihoods across a flight's segments, or use a hidden Markov model with runways (and "not approaching") as hidden states. The association then stays stable and grows more confident as the aircraft approaches, which replaces R1's simple hysteresis.
- **Check calibration.** The output should be a probability for each runway. Check it with reliability plots or the Brier score (that is, whether an association made with 80% confidence is right about 80% of the time).

### R5. Calibrate alert thresholds and require persistence

- **Set thresholds from data** with conformal prediction: for each distance step, choose the threshold from the distribution of deviation scores on held-out normal approaches, to hit a target false-alarm rate. This doesn't depend on the Gaussian assumption (4.5).
  - For reference: if the Gaussian model were exactly right, the squared score would follow a chi-square distribution with 2 degrees of freedom, and the current 5.0 would be exceeded with probability e^(−12.5) ≈ 3.7 × 10⁻⁶. In practice it will be exceeded much more often.
- **Require persistence before alerting** with a sequential test such as CUSUM, so a single noisy point can't trigger an alert but a sustained trend can.
- Tune the target false-alarm rate and the persistence settings with R3, and measure them with R2.

### R6. Model several approach paths per runway

- Fit a mixture of paths per runway. Section 6 gives the method, based on Gaffney's work, and a staged plan. It tightens each path's spread (fixing 4.4) and supersedes the per-distance DBSCAN / `TrajectoryTree` plan.
- **Model correlations:** a full angle–altitude covariance at each step and, in the spline stage of section 6, smoothness from one step to the next.
- **Handle thin data.** `MeanAngleAndAltitude.positionsCount` is stored but never used. Options:
  - Set a minimum count per step.
  - Shrink sparse steps toward their neighbours.
  - Put Bayesian priors on the standard deviations.

### R7. Address wrong-runway and taxiway approaches

- **Document the limit in 4.3.** Without clearance data, a well-flown approach to the wrong runway cannot be told apart from a normal one.
- **Model taxiways as hazards.** Add geometric "targets" for taxiway centerlines next to runways, such as SFO's Taxiway C, where AC759 lined up. If an aircraft fits a taxiway better than any runway, raise an alert rather than make an association. These targets can come from geometry, since there are no normal approaches to taxiways to learn from.
- **Use the runways currently in use as a prior.** Infer which runways are active from recent landings (R4's class priors). An approach to an inactive runway is suspicious, and the prior also strengthens association.

### R8. Improve the inputs

- **Clean the training labels.** The documentation of `ApproachAndLanding.newOption` warns that takeoff rolls, go-arounds and low overflights can be mislabeled as landings. Filter them, for example by ground speed on the runway or by the altitude at the threshold crossing. Then hand-check a sample to estimate how accurate the labeler is. Go-arounds that are filtered out are useful as positive examples in R2. Ideas and findings are in [landing-labeling.md](landing-labeling.md).
- **Add features** for association: ground speed, vertical rate, track angle, and how far the track is from the runway heading.
- **Compare a discriminative model.** Train logistic regression or gradient-boosted trees for association. The per-runway Gaussian models remain the basis for measuring deviation, since that needs a model of normal approaches.

### R9. Make results reproducible

- Record each run's input files, settings, code version and metrics. Even a CSV file of results per run would work.
- Move `Pipeline` and `PipelineMain` out of `src/test` into a proper training and evaluation entry point under `src/main`.

---

## 6. Relation to Scott Gaffney's curve-aligned clustering

When the project started, the developer looked at Scott Gaffney's work on curve-aligned clustering as a possible approach, but found it hard to understand and implement. A Matlab implementation, probably Gaffney's own **Curve Clustering Toolbox (CCToolbox)**, didn't get far. This section explains how that work relates to the current code and how to adopt its most useful part (R6).

**Sources** (cited from memory; check the details): Gaffney's PhD thesis (UC Irvine, 2004) and his papers with Padhraic Smyth:
- "Trajectory Clustering with Mixtures of Regression Models" (KDD 1999)
- "Curve Clustering with Random Effects Regression Mixtures" (AISTATS 2003)
- "Joint Probabilistic Curve Clustering and Alignment" (NIPS 2004)

### 6.1 The method in three layers

1. **A mixture of regression models.** Each trajectory is treated as a curve, such as position as a function of time. Each cluster has an average curve, fitted as a polynomial or spline. A trajectory is assumed to come from one cluster, plus noise. The model is fitted with EM (expectation–maximization), which alternates two steps:
   - **E-step:** for each trajectory, compute how likely it is to belong to each cluster, using the whole curve.
   - **M-step:** refit each cluster's curve by least squares, weighting each trajectory by how likely it is to belong to that cluster.

   Because it's regression, curves of different lengths and sampling rates are handled naturally.
2. **Random effects.** Each trajectory may deviate from its cluster's curve in a systematic way, for example by being shifted slightly, and the model estimates that shift for each trajectory.
3. **Curve alignment.** Curves with the same shape but different start times or places are lined up by estimating a time shift and scale for each one, inside the same EM loop.

Layer 3, combined with layer 2, is where the math gets heavy: the EM steps need approximations and the notation becomes dense.

### 6.2 Why this project mostly doesn't need alignment

Alignment exists to answer the question "which point on this curve matches which point on that one?" This code answers it with geometry instead of statistics: **every approach is indexed by distance to the runway's reference point** (`TrajectoryUtils.interpolateAtIntervals`). Every landing ends at the same physical place, so a given distance means the same thing for every flight. That fixes the alignment exactly, so layer 3 is largely unnecessary here.

What is still valuable is **layer 1, the mixture**: letting each runway have several typical approach paths, such as the README's paths that join at CEPIN. Clustering each distance step separately, as in the DBSCAN / `TrajectoryTree` plan, has a problem that `TrajectoryTree`'s own comments point out: it doesn't link clusters at one distance to clusters at the next. A whole-curve mixture assigns **whole flights** to a path, which avoids that problem. It also lets a flight still on approach be associated with a specific path, which then tells the deviation scoring (R1, R5) which path's spread to use.

### 6.3 The current model is the one-cluster case

`ApproachModel` holds an average and standard deviation for angle and altitude at each 100 m step, and treats them as independent. That is a Gaussian mixture with **one** cluster over the distance steps. Generalizing it to K clusters per runway reuses existing pieces:

- **E-step:** for each training approach and each cluster k, add up the Gaussian log-likelihoods over the distance steps that approach covers, add log π_k (the cluster's weight), then convert the totals to membership weights. Steps the approach doesn't cover are left out, so trajectories of different lengths work naturally. Use log-sum-exp when converting, to avoid numerical underflow.
- **M-step:** recompute π_k and each cluster's weighted average and standard deviation at each step. This is `ApproachModeling.meanAngleAndAltitude` with weights added. Set a minimum standard deviation, or the fit can collapse onto a single flight.
- **Initialization:** k-means++ on the resampled vectors, or several random starts, keeping the fit with the highest likelihood.
- **Choosing K:** BIC, or likelihood on held-out data (R3).
- **Prediction:** applied to a flight that is still on approach, the same E-step gives a probability for each runway and path. This is the evidence accumulation in R4.

### 6.4 Staged plan

| Stage | Change | Corresponds to |
|---|---|---|
| 1 | The K-cluster mixture per runway on the existing 100 m grid (section 6.3) | Layer 1, without smoothing |
| 2 | Replace the separate per-step values with smooth spline curves of angle(d) and altitude(d), fitted in the M-step by weighted least squares | Layer 1 as Gaffney formulates it |
| 3 | A per-flight random effect (such as a constant altitude or lateral offset), only if evaluation (R2) shows consistent offsets | Layer 2 |
| — | Skip curve alignment unless evidence shows distance indexing isn't enough | Layer 3 |

**Implementation note:** angles near a runway's approach course are small and don't wrap around. Measuring them relative to the runway centerline lets the M-step use ordinary weighted averages instead of circular statistics.

Evaluate each stage against the current one-cluster model, using the R2 metrics: the false-alarm rate at a fixed detection rate should fall.

---

## 7. Notes for a future coding session

- **Order of work:**
  1. R1 and R2. They can be done in parallel, and R2's synthetic deviations are R1's acceptance test.
  2. R3.
  3. R5, then R4.
  4. R6, starting with Stage 1 of section 6.
  5. R7 and R8.

  R9 can be done alongside the others.
- **Context:** `README.md` describes the goal and the incidents that motivate it. The "Future Development" section plans approach-path clustering, alerting, and model display, which R6 and R5 inform.
- **Data:** the OpenSky data lives outside the repository, at the absolute path in `PipelineMain` (`inputDir`). Confirm it is available before planning runs. A small sample, merged into a few files, is in the repository for `PipelineSpec`.
- **Tests:** the project uses specs2 (for example `modeling/ApproachModelSpec.scala`). Add specs alongside any new scoring, association or evaluation code.
- **Downstream contract:** the output JSON (`io/Output.openSkyTrajectoriesToJson`) is read by `visualization/`. R1 (association status) and R4 (probabilities) change the shape of a fit. Update the TypeScript models in `visualization/src/model/` to match.
- **Project conventions:** see the repository's `CLAUDE.md` and the user's memory notes. In particular, draft changes and wait for review before committing.
