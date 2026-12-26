# Handoff: approach-tunnel-prototype

Session: session_011FkPU5j1fArJneHzmeDSpT · Started from: /home/user/approachminder (cloud; mostly worked in `visualization/`) · Dates: 2026-10-17–2026-12-26

## Summary
This session designed and prototyped a CesiumJS "tunnel in the sky" for the visualization: elliptical cross sections ("gates") along a runway's approach path. Eventually, each gate's size would show the historical horizontal and vertical deviation at that distance from the threshold. A working prototype for KSFO Runway 28L is committed and pushed. Gate sizes are placeholders, and several assumptions and follow-ups remain open. The session also surveyed other tunnel-in-the-sky efforts and the NTSB's Asiana 214 animation, for context only.

## Items

### Merge the tunnel prototype branch
- **Status:** decided, not started
- **Description:** The prototype is on branch `claude/cesiumjs-elliptical-pipe-37tezw`, one commit ahead of `b75e38c`. No pull request has been opened (the developer didn't ask for one). It needs review and a decision on whether it merges as is or waits for real gate sizes.
- **Decisions so far:** None about merging.
- **Open questions:** Merge now with placeholder sizes behind `?tunnel=false`, or wait for "Size gates from historical deviation"? Should the tunnel be on by default?
- **Dependencies:** Every other item below builds on this code.
- **Pointers:** Commit `9383961`; `visualization/src/lib/utils/tunnel.ts`, `visualization/test/tunnel.test.ts`, `visualization/src/App.svelte`.

### Size gates from historical deviation
- **Status:** decided, not started
- **Description:** The point of the tunnel is that each gate's horizontal and vertical semi-axes show how far real traffic has historically deviated from the ideal path at that distance. Right now the radii are placeholders, shrinking steadily from 45 × 20 m at 2 km to 36 × 16 m at 100 m.
- **Decisions so far:** Each gate is built at its own true radii rather than by stretching one shared shape, so wall thickness stays even. The **inner** ellipse represents the deviation, with the wall built outward from it. Sizes are fixed per gate; there is no dynamic scaling.
- **Open questions:** Which statistic sets the size (for example k·σ, or a percentile)? Does it come from the `analysis` module's approach model (`verticalDevMeters` / `horizontalDevMeters` in `ApproachSegment`), or is it precomputed into the visualization's data? Per runway or per approach? Gate spacing and range may need to change to match the data's resolution.
- **Dependencies:** Needs a data source from the analysis side. "Generalize beyond KSFO 28L" will likely share the same data path.
- **Pointers:** `ksfo28LTunnelSpec` (`farGate` / `nearGate`) and `computeApproachGates()` in `visualization/src/lib/utils/tunnel.ts`; `visualization/src/lib/model/ApproachSegment.ts`.

### Verify the glidepath height assumptions
- **Status:** decided, not started
- **Description:** Gate heights use a threshold height of −29 m relative to the WGS84 ellipsoid (about 3 m above sea level, plus the roughly −32 m geoid offset at SFO). They also use a 17 m (about 55 ft) threshold crossing height on a 3° slope. Both are approximations. Trajectory altitudes are OpenSky geometric altitudes, which are passed to Cesium unchanged as ellipsoid heights. At around 2 km out, the gate centers came within a few meters of the "ideal" path implied by `data.json`'s approach deviations.
- **Decisions so far:** Gate heights use ellipsoid heights, to match the trajectory data. Gate axes are horizontal, not tilted 3°; the difference over a 4 m gate is negligible.
- **Open questions:** The actual threshold crossing height and threshold elevation from the 28L approach chart. Whether to compute the geoid offset rather than hard-code it.
- **Dependencies:** None.
- **Pointers:** `thresholdHeightMeters`, `thresholdCrossingHeightMeters` and the comment above `ksfo28LTunnelSpec` in `tunnel.ts`.

### Generalize beyond KSFO 28L
- **Status:** idea
- **Description:** The tunnel's settings are hard-coded for KSFO 28L in `tunnel.ts`, with threshold coordinates copied from `analysis/src/test/scala/.../data/Airports.scala`. A real feature would need tunnels for whichever runways the data covers.
- **Decisions so far:** The settings are already a data object (`ApproachTunnelSpec`), so adding runways is mainly a data-sourcing question.
- **Open questions:** Where runway and threshold data should live for the visualization (exported by the analysis module, or a config file?). How height assumptions are handled at each airport.
- **Dependencies:** "Verify the glidepath height assumptions"; "Size gates from historical deviation".
- **Pointers:** `ApproachTunnelSpec`, `ksfo28LTunnelSpec` in `tunnel.ts`.

### Gate placement range
- **Status:** decided, not started (revisit)
- **Description:** There are 20 gates, every 100 m from 2,000 m down to 100 m from the threshold, as the developer specified. The developer's request ("starting 2 km from the threshold, every 100 meters") didn't say where to stop. A gate at the threshold itself would reach into the ground at the placeholder size, so the last gate is at 100 m.
- **Decisions so far:** 2,000 m to 100 m, every 100 m.
- **Open questions:** Extend further out (the app already treats aircraft within 10 km as "on approach")? Include a gate at the threshold once real sizes are known?
- **Dependencies:** "Size gates from historical deviation".
- **Pointers:** `firstGateDistanceMeters`, `lastGateDistanceMeters`, `gateSpacingMeters` in `ksfo28LTunnelSpec`.

### Showing when an aircraft passes outside a gate
- **Status:** idea
- **Description:** The developer first wanted gates to enlarge as an aircraft flies through their wall, so it never appears to fly through the wall. That was **tabled**: enlarging a gate hides the moment an aircraft leaves the historical envelope, which is arguably the visualization's most telling event, and briefly breaks what the gate's size means. Alternatives discussed: color the gate red or flash it when an aircraft passes outside it, or fade it while an aircraft passes through.
- **Decisions so far:** Dynamic enlargement is tabled. Whatever replaces it should be worked out from the clock's current time each frame (a `scene.preRender` listener), not from one-off events, so that scrubbing the timeline stays correct.
- **Open questions:** Whether to do any of this; which effect to use. The per-frame test sketched in this session transforms the aircraft's position into each gate's frame and checks `(x/a)² + (z/b)² > 1`, with margins for wingspan.
- **Dependencies:** "Size gates from historical deviation", since the effect only means something with real sizes.
- **Pointers:** All gates are in one `Primitive`, so per-gate color or visibility can change at runtime through `primitive.getGeometryInstanceAttributes(id)`; `setGateShown()` in `tunnel.ts` already does this for visibility.

### Check the tunnel against real terrain, imagery and traffic
- **Status:** decided, not started
- **Description:** The prototype was checked only in headless Chromium, with no Cesium ion token: no terrain, no imagery, no aircraft. Upright orientation, descent, shrinking and per-gate hiding all looked right. Nobody has yet seen it in the real app with terrain and the recorded approaches flying through it.
- **Decisions so far:** Translucent magenta (`#ff40ff`, alpha 0.5), 1 m wall, 4 m gate length.
- **Open questions:** Whether the color, transparency, wall thickness and length read well against real imagery. Whether overlapping translucent gates sort correctly when viewed down the tunnel (order-independent translucency is on by default). Whether aircraft visibly pass through the gates where expected.
- **Dependencies:** Needs the developer's `approachminder-config.json` (ion token).
- **Pointers:** The color is set in `visualization/src/App.svelte` where the tunnel is created.

### Show/hide control in the UI
- **Status:** idea
- **Description:** The tunnel can be hidden with the URL parameter `?tunnel=false`, as a whole with `primitive.show`, or one gate at a time with `setGateShown(primitive, "gate-<distance>", shown)`. There is no on-screen control.
- **Decisions so far:** None.
- **Open questions:** Whether a toggle (whole tunnel, or per runway) belongs in the UI.
- **Dependencies:** None.
- **Pointers:** `showTunnel` in `App.svelte`; `setGateShown()` in `tunnel.ts`.

### Clarify the geometry comments
- **Status:** idea
- **Description:** The developer asked what `// Each surface gets its own vertices, so that normals are discontinuous at the pipe's edges.` meant. The comment is terse; I offered to reword it along the lines of "Duplicate vertices at the rims so each surface keeps its own normal, which keeps the edges crisp." The explanations of triangles and counterclockwise corner order (the winding comment) could also be captured briefly in comments if wanted.
- **Decisions so far:** None; the offer wasn't taken up.
- **Open questions:** Whether to change the comments.
- **Dependencies:** None.
- **Pointers:** `visualization/src/lib/utils/tunnel.ts` around line 228 (the comment), line 264 (the winding comment).

### Record the research on other tunnel-in-the-sky efforts
- **Status:** idea
- **Description:** The session surveyed earlier work, all in chat; nothing was saved to the repo:
  - research: Wilckens's 1973 "Kanal" display, Grunwald 1980–81, TU Delft (Mulder's 1999 thesis), NASA Langley's pathway studies;
  - avionics: Chelton FlightLogic (about 2003), Garmin synthetic vision "Pathways" (about 2008), Dynon SkyView "Highway in the Sky" (2016);
  - towers: augmented-reality work by NASA, SESAR RETINA and NLR (labels, no tunnels);
  - flight data monitoring replays: CEFA, AirFASE, Aerobytes.

  Conclusion: no one found visualizes a tunnel sized from historical deviations of real ADS-B traffic, seen from outside. That's ApproachMinder's distinguishing idea. A curated screenshot gallery was built in the earlier container's scratch space and **no longer exists**.
- **Decisions so far:** None.
- **Open questions:** Whether to keep a short related-work note (for example in `misc/` or the README).
- **Dependencies:** None.
- **Pointers:** Key sources: Mulder's thesis (TU Delft repository), NASA NTRS 20040056018 and 20050206398, NASA Spinoff 20060022024.

### NTSB Asiana 214 animation tooling
- **Status:** idea (low priority)
- **Description:** The developer asked what technology the NTSB used for its Asiana 214 animation. The public docket (DCA13MA120) and final report AAR-14/01 don't name the software. The docket does show the inputs: flight data and quick-access recorders, the cockpit voice recorder, radar, Boeing/NTSB calculations of PAPI position and eye height, and **ADS-B GPS time as the reference clock for lining up all sources**. Other NTSB dockets show X-Plane `.fdr` files and Google Earth backgrounds used in other cases.
- **Decisions so far:** None.
- **Open questions:** The actual tools; the only route is to ask NTSB Records Management.
- **Dependencies:** None.
- **Pointers:** Aircraft Performance Study, Exhibit 13B, in the DCA13MA120 docket.

## Completed
- Recommended an approach for the gates: custom geometry in a single `Primitive`, with per-gate visibility and color, rather than `PolylineVolumeGraphics` or glTF models. Dynamic per-frame scaling was considered and tabled.
- Prototype tunnel for KSFO 28L, committed and pushed on `claude/cesiumjs-elliptical-pipe-37tezw`: commit `9383961`.
  - `tunnel.ts`: `computeApproachGates`, `ellipticalPipeGeometry`, `createApproachTunnelPrimitive`, `setGateShown`.
  - Wiring in `App.svelte`, and the `?tunnel=false` parameter.
  - 8 new tests: geometry bounds, corner order, gate spacing and distances, 3° heights, orientation, shrinking.
  - At commit time, `npm run check` passed (with a dummy config file) and all 37 tests passed.
- Survey of other tunnel-in-the-sky efforts, and the NTSB animation question: answered in chat; the follow-ups are above.

Note on context: the session moved to a new cloud container before this handoff. Scratch files from the earlier container (prototype screenshots, the downloaded image gallery, papers) are gone. Everything above about the code comes from the pushed commit, which is the current branch head.
