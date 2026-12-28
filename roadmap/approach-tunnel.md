# Approach tunnel ("tunnel in the sky")

Show each runway's approach path in the visualization as a series of elliptical gates. Each gate's horizontal and vertical size shows how far real traffic has historically deviated from the ideal path at that distance from the threshold. As far as a survey of related work could find, no one else visualizes a tunnel sized from the historical deviations of real ADS-B traffic, seen from outside. That makes it ApproachMinder's distinguishing idea.

## Current state

A working prototype for KSFO Runway 28L is on branch `claude/cesiumjs-elliptical-pipe-37tezw`, in commit 9383961, written in a Claude Code web session. It:

- builds custom geometry: all gates are in a single Cesium `Primitive`, with per-gate visibility and color.
- places 20 gates every 100 m, from 2,000 m down to 100 m from the threshold, on a 3° glidepath.
- uses **placeholder sizes**, shrinking from 45 × 20 m to 36 × 16 m.
- draws gates in translucent magenta (`#ff40ff`, alpha 0.5), with a 1 m wall and a 4 m length.
- can be hidden with the URL parameter `?tunnel=false`.
- has 8 tests in `visualization/test/tunnel.test.ts`.

**The branch is 35 commits behind `main`.** It branched at b75e38c (2026-10-12), before the visualization code review. Since then, `main` has flattened `src/lib/`, renamed models, and switched from `null` to `undefined`. The data format's unification added more renames on top: `ApproachSegment` → `ModelFit`, and `verticalDevMeters` → `verticalDeviation`. The prototype isn't meant to be merged: it serves as a reference for a fresh implementation.

It has only been checked in headless Chromium, with no Cesium ion token: no terrain, no imagery, no aircraft.

## Work items

### 1. Implement the tunnel on current `main`
Implement it fresh rather than merging the prototype, using the prototype as a reference.

- **Open questions:** ship it with placeholder sizes, or wait for item 3? Should the tunnel be on by default?

### 2. Check against real terrain, imagery and traffic
Run it in the real app with the ion token.

- **Open questions:**
  - Do the color, transparency, wall thickness and length read well against real imagery?
  - Do overlapping translucent gates sort correctly when viewed down the tunnel?
  - Do aircraft visibly pass through the gates where expected?

### 3. Size gates from historical deviation
This is the point of the tunnel.

- **Decided:**
  - Each gate is built at its own true size, rather than by stretching one shared shape, so wall thickness stays even.
  - The **inner** ellipse represents the deviation, with the wall built outward from it.
  - Sizes are fixed per gate; there's no dynamic scaling.
- **Open questions:**
  - Which statistic sets the size: k·σ, or a percentile?
  - Does the size come from the analysis module's approach model, or is it precomputed into `data.json`?
  - Per runway, or per approach path? See R6 (several paths per runway) in [ml-recommendations.md](ml-recommendations.md).
  - Gate spacing may need to change to match the data's resolution.
- **Depends on:** a data path from the analysis side.

### 4. Verify the glidepath height assumptions
The prototype assumes:
- a threshold height of −29 m relative to the WGS84 ellipsoid: about 3 m above sea level, plus a hard-coded geoid offset of about −32 m at SFO.
- a 17 m (about 55 ft) threshold crossing height on a 3° slope.

- **Open questions:**
  - What are the actual values on the 28L approach chart?
  - Should the geoid offset be computed rather than hard-coded?
- **Decided:**
  - Gate heights use ellipsoid heights, to match OpenSky's geometric altitudes.
  - Gate axes are horizontal, not tilted 3°; the difference is negligible.

### 5. Generalize beyond KSFO 28L
The settings are hard-coded in `ApproachTunnelSpec` / `ksfo28LTunnelSpec`, with threshold coordinates copied from `Airports.scala`.

- **Open questions:**
  - Where should runway data for the visualization come from: exported by the analysis module, or a config file?
  - How should height assumptions be handled at each airport?
- **Depends on:** items 3 and 4.

### 6. Gate placement range
Gates currently run from 2,000 m down to 100 m. There's no gate at the threshold itself, because at the placeholder size it would reach into the ground.

- **Open questions:**
  - Extend further out? The app treats aircraft within 10 km as "on approach".
  - Add a gate at the threshold once real sizes are known?

### Also in the first delivery: retake the README's screenshots
The README's three screenshots (`images/`) predate the regenerated `data.json`. The runways, threshold distances and table order still match, but some deviations and standard deviations have shifted slightly. The header image (DAL1152 at 18:51:01) changes the most. Also, the 18:51:17 screenshot shows DAL1152 after its trajectory ends, which the current app no longer does. Retake them with the tunnel showing, and check the walkthrough's text against the new screenshots.

### 7. Show when an aircraft passes outside a gate
The first idea was to enlarge a gate as an aircraft flies through its wall. That's **tabled**, because it hides the moment an aircraft leaves the historical envelope, arguably the most telling event.

- **Alternatives:** color the gate red or flash it when an aircraft passes outside it, or fade it while an aircraft passes through.
- **Constraint:** compute this from the clock's current time each frame (`scene.preRender`), not from one-off events, so that scrubbing the timeline stays correct.
- **Sketch:** transform the aircraft's position into each gate's frame and test `(x/a)² + (z/b)² > 1`, with a margin for wingspan. Per-gate color is changed with `primitive.getGeometryInstanceAttributes(id)`.
- **Depends on:** item 3.

### 8. Show/hide control in the UI
Today the only control is `?tunnel=false`. Add an on-screen toggle, for the whole tunnel or per runway?

## Minor and low-priority items
- **Clarify the geometry comments** in `tunnel.ts`, around the comment on duplicate rim vertices and the counterclockwise-winding comment.
- **Record the related-work survey.** Prior tunnel-in-the-sky work found:
  - research: Wilckens's 1973 "Kanal" display; Grunwald 1980–81; Mulder's TU Delft thesis (1999); NASA Langley's pathway studies (NTRS 20040056018, 20050206398; Spinoff 20060022024).
  - avionics: Chelton FlightLogic; Garmin's synthetic vision "Pathways"; Dynon SkyView's "Highway in the Sky".
  - towers: augmented-reality work by NASA, SESAR RETINA and NLR, which shows labels rather than tunnels.
  - flight data monitoring replays: CEFA, AirFASE, Aerobytes.
- **NTSB's Asiana 214 animation tooling.** The software isn't named in the public docket (DCA13MA120) or the final report (AAR-14/01). The docket does show ADS-B GPS time used as the reference clock for lining up all data sources (Exhibit 13B). The only route to the actual tools is asking NTSB Records Management.
