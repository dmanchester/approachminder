<script lang="ts">
  import { onMount } from "svelte";
  import { SplitPane } from "@rich_harris/svelte-split-pane";
  import { type Entity, Ion, IonResource, JulianDate, Viewer } from "cesium";
  import "cesium/Build/Cesium/Widgets/widgets.css";

  import AircraftTable from "./components/AircraftTable.svelte";
  import { type Position } from "./model/Position";
  import { type PositionWrapper } from "./model/PositionWrapper";
  import { type Trajectory } from "./model/Trajectory";
  import {
    type TrajectoryCollectionData,
    toTrajectoryCollection,
  } from "./model/TrajectoryCollectionData";
  import { TrajectoryEntityPairs } from "./utils/TrajectoryEntityPairs";
  import {
    aircraftLabel,
    configureViewer,
    createCesiumEntity,
    viewerOptions,
  } from "./utils/ui";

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

  let timeSecs: number | undefined = $state(); // whole seconds since the epoch (see https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Date/getTime)
  // timeSecs reflects a rounding down of the CesiumJS viewer's clock time to the whole second, the resolution of the
  // data.
  //
  // This rounding ensures timeSecs' value changes only once per second of clock time.
  //
  // As a result, Svelte only updates what's derived from timeSecs when necessary, not on every clock tick.
  //
  // timeSecs is a number, not a JulianDate (the type the viewer uses), because Svelte compares values by reference:
  // each tick would bring a new JulianDate instance, even for the same second, and Svelte would update on every tick.
  //
  // In a benchmark, eliminating unnecessary Svelte updates via this rounding reduced the CPU time spent in application
  // or Svelte code by 95%, from 902 µs per frame to 41 µs per frame.

  // The aircraft the user has selected, in the table or the 3D view. undefined if none.
  let icao24ToTrack: string | undefined = $state(
    approachMinderConfig.firstICAO24ToTrack,
  );

  // Whether this component itself is setting viewer.trackedEntity, as opposed to the user doing so in the 3D view.
  let settingTrackedEntity = false;

  let time = $derived(
    timeSecs !== undefined
      ? JulianDate.fromDate(new Date(timeSecs * 1000))
      : undefined,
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

        icao24ToTrack = trajectoryEntityPairs.trajectoryFor(entity)?.icao24;
      });

      viewer.clock.onTick.addEventListener(() => {
        // This gets called very frequently, even when the clock is stopped!
        const date = JulianDate.toDate(viewer.clock.currentTime);
        // Round down to the whole second, as discussed in timeSecs' declaration.
        timeSecs = Math.floor(date.getTime() / 1000);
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
