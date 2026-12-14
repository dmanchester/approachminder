<script lang="ts">
  import { onMount } from "svelte";
  import { SplitPane } from "@rich_harris/svelte-split-pane";
  import { type Entity, Ion, IonResource, JulianDate, Viewer } from "cesium";
  import "cesium/Build/Cesium/Widgets/widgets.css";

  import AircraftTable from "./lib/components/AircraftTable.svelte";
  import { type Position } from "./lib/model/Position";
  import { type PositionWrapper } from "./lib/model/PositionWrapper";
  import { type Trajectory } from "./lib/model/Trajectory";
  import {
    type TrajectoryCollectionData,
    toTrajectoryCollection,
  } from "./lib/model/TrajectoryCollectionData";
  import { TrajectoryEntityPairs } from "./lib/utils/TrajectoryEntityPairs";
  import {
    aircraftLabel,
    configureViewer,
    createCesiumEntity,
    viewerOptions,
  } from "./lib/utils/ui";

  import { partition } from "lodash";

  import trajectoriesFromJSON from "./data.json";
  import approachMinderConfig from "../approachminder-config.json";

  const urlParams = new URLSearchParams(window.location.search);
  const useBingImagery = urlParams.get("bing") === "true";

  const maxThresholdDistanceMetersForApproach = 10000;

  Ion.defaultAccessToken = approachMinderConfig.cesiumIon.accessToken;

  // Hydrate the JSON-sourced data into "real" objects.
  const trajectoryCollection = toTrajectoryCollection(
    trajectoriesFromJSON as unknown as TrajectoryCollectionData,
  );

  let viewer: Viewer;
  let trajectoryEntityPairs: TrajectoryEntityPairs;
  // Regarding initialization of the above variables *not* occurring here:
  //
  //   * viewer: Can only be initialized in the onMount() handler.
  //
  //   * trajectoryEntityPairs: Initialization involves an asynchronous call--IonResource.fromAssetId()--which can't be
  //     done here.

  let initialized = $state(false);

  let jsTime: number | null = $state(null); // milliseconds since the epoch (see https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Date/getTime)
  // It would be preferable if this were a JulianDate, the type used natively by the CesiumJS viewer (and indeed,
  // through commit f796071c, this code relied on a JulianDate).
  //
  // However, using JulianDate leads to unnecessary Svelte re-rendering when the CesiumJS viewer is paused.
  //
  // Even when paused, the viewer's clock continues to emit onTick events. They are for the same moment in time,
  // represented by a new JulianDate instance on each tick.
  //
  // Svelte's change-detection logic compares the instances by reference equality. (It does not appear to support
  // user-defined notions of equality.) It concludes that successive instances from a paused viewer constitute a
  // difference and triggers a re-render.
  //
  // By instead using a number-based representation of time, we enable Svelte to correctly determine when the moment in
  // time has actually changed.

  // The aircraft the user has selected, in the table or the 3D view. null if none.
  let icao24ToTrack: string | null = $state(
    approachMinderConfig.firstICAO24ToTrack,
  );

  // Whether this component itself is setting viewer.trackedEntity, as opposed to the user doing so in the 3D view.
  let settingTrackedEntity = false;

  let time = $derived(
    jsTime !== null ? JulianDate.fromDate(new Date(jsTime)) : null,
  );

  let positions = $derived(
    time
      ? trajectoryCollection.latestPositionsAsOf(time)
      : new Array<Position>(),
  );

  let [positionWrappersAircraftOnApproach, positionWrappersOtherAircraft] =
    $derived.by(() => {
      if (!time) {
        return [new Array<PositionWrapper>(), new Array<PositionWrapper>()];
      }

      const positionWrappers: Array<PositionWrapper> = positions.map(
        (position) => ({
          position: position,
          aircraftLabel: aircraftLabel(position.trajectory),
          ageSecs: JulianDate.secondsDifference(time, position.time),
        }),
      );

      return partition(positionWrappers, (wrapper) => {
        const approachSegment = wrapper.position.approachSegment;
        return (
          approachSegment &&
          approachSegment.thresholdDistanceMeters <
            maxThresholdDistanceMetersForApproach
        );
      });
    });

  $effect(() => {
    // Change the tracked entity.
    if (initialized) {
      // apply this effect only once viewer and trajectoryEntityPairs have been initialized
      const position = positions.find(
        (position) => position.trajectory.icao24 === icao24ToTrack,
      );
      // If the aircraft to track isn't in flight at this time, stop tracking it. icao24ToTrack is unchanged, so if the
      // user moves the clock back to when the aircraft was in flight, this tracks it again.
      settingTrackedEntity = true;
      viewer.trackedEntity = position
        ? trajectoryEntityPairs.entityFor(position.trajectory)
        : undefined;
      settingTrackedEntity = false;
    }
  });

  onMount(() => {
    // This callback is deliberately synchronous: onMount() only uses a cleanup function that the callback returns
    // directly, and an async callback would return a Promise instead. The asynchronous setup runs in the async function
    // invoked below.

    viewer = new Viewer("cesiumContainer", viewerOptions(useBingImagery));
    configureViewer(
      viewer,
      trajectoryCollection.earliestTime(),
      trajectoryCollection.latestTime(),
      trajectoryCollection.earliestTime(),
    );

    void (async () => {
      let airplaneIonResource: IonResource;
      try {
        airplaneIonResource = await IonResource.fromAssetId(
          approachMinderConfig.cesiumIon.assetIdAirplane,
        );
      } catch (error) {
        // TODO If this component is torn down while the model is loading (in practice, by a hot reload during
        // development), the viewer is already destroyed when we get here, and the call below would likely fail with an
        // "Uncaught (in promise)" console error. If that becomes bothersome, skip the call when viewer.isDestroyed().
        viewer.cesiumWidget.showErrorPanel(
          "Couldn't load the airplane model",
          "Check the Cesium ion access token and asset ID in approachminder-config.json, and the network connection.",
          String(error),
        );
        return;
      }

      // TODO As above: if this component was torn down while the model was loading, the viewer is already destroyed,
      // and the code below would likely fail with an "Uncaught (in promise)" console error. If that becomes bothersome,
      // return here when viewer.isDestroyed().

      trajectoryEntityPairs = new TrajectoryEntityPairs(
        trajectoryCollection.trajectories.map(
          (trajectory): [Trajectory, Entity] => [
            trajectory,
            createCesiumEntity(trajectory, airplaneIonResource),
          ],
        ),
      );
      trajectoryEntityPairs.entities().forEach((entity) => {
        viewer.entities.add(entity);
      });

      // When the user starts tracking an aircraft in the 3D view (by double-clicking it, or with the info box's camera
      // button), select it, as clicking it in the table does. When the user stops tracking (by double-clicking empty
      // space, or with the camera button), clear the selection.
      viewer.trackedEntityChanged.addEventListener((entity) => {
        if (settingTrackedEntity) {
          return;
        }

        icao24ToTrack =
          trajectoryEntityPairs.trajectoryFor(entity)?.icao24 ?? null;
      });

      viewer.clock.onTick.addEventListener(() => {
        // This gets called very frequently, even when the clock is stopped!
        jsTime = JulianDate.toDate(viewer.clock.currentTime).getTime();
      });

      initialized = true;
    })();

    // Destroy the viewer when this component is torn down. In practice, that only happens during development, when a
    // hot reload replaces the component; without this, each hot reload would leave the old viewer running.
    return () => viewer.destroy();
  });
</script>

<SplitPane type="rows">
  {#snippet a()}
    <section>
      <div id="cesiumContainer"></div>
    </section>
  {/snippet}
  {#snippet b()}
    <section id="tableSection">
      <h1>Aircraft on Approach</h1>
      <AircraftTable
        positionWrappers={positionWrappersAircraftOnApproach}
        showApproachSegments={true}
        bind:icao24ToTrack />
      <h1>Other Aircraft</h1>
      <AircraftTable
        positionWrappers={positionWrappersOtherAircraft}
        showApproachSegments={false}
        bind:icao24ToTrack />
      <div id="bottomRightBox">
        <div id="appName">
          <b
            ><a
              href="https://github.com/dmanchester/approachminder#approachminder"
              target="_blank">ApproachMinder</a
            ></b>
        </div>
        <!--
          The space after "by" is written as &#32; because prettier-plugin-svelte (4.1.1 and 4.2.0) deletes a literal
          space between text and an inline element when the text follows a block element.
        -->
        ADS-B data by&#32;<a href="https://opensky-network.org/" target="_blank"
          >OpenSky Network</a>
      </div>
    </section>
  {/snippet}
</SplitPane>

<style>
  #cesiumContainer {
    height: 100%;
  }

  #tableSection {
    width: auto;
    overflow: visible;
    font-family: sans-serif;
    font-size: small;
    /* Can also do padding-left, padding-right */
    margin-left: 16px;
    margin-right: 16px;
  }

  #bottomRightBox {
    position: fixed;
    bottom: 16px;
    right: 32px;
    text-align: right;
    background-color: white; /* default background is transparent; workaround to make it opaque (and white) */
  }

  #appName {
    font-size: medium;
    margin-bottom: 8px;
  }
</style>
