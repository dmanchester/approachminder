import {
  Cartesian3,
  ClockRange,
  Entity,
  ImageryLayer,
  IonImageryProvider,
  type IonResource,
  JulianDate,
  SampledPositionProperty,
  Terrain,
  TimeInterval,
  TimeIntervalCollection,
  VelocityOrientationProperty,
  Viewer,
} from "cesium";

import { type Trajectory } from "../model/Trajectory";

// TODO This function's ImageryLayer.fromProviderAsync(IonImageryProvider.fromAssetId(...)) call (conditionally invoked)
// presumably has a precondition of Ion.defaultAccessToken being set. Its Terrain.fromWorldTerrain() call (always
// invoked) may, too. -- That precondition should be formalized. If it's a precondition of both calls, it probably makes
// sense to simply document it. -- However, if the precondition only applies to the ImageryLayer.fromProviderAsync()
// call, one way to deal with it would be to change this function's API to force calling code to meet the precondition:
// add an argument of "altBaseLayer?: Promise<ImageryProvider>". -- The IonImageryProvider.fromAssetId(3954) invocation
// would then move to the calling code, which would only perform it if Bing imagery *weren't* desired.
export function viewerOptions(
  useBingImagery: boolean,
): Viewer.ConstructorOptions {
  const options: Viewer.ConstructorOptions = {
    baseLayerPicker: false,
    geocoder: false,
    homeButton: false,
    sceneModePicker: false,
    terrain: Terrain.fromWorldTerrain(),
    // Using "terrain: ..." instead of "terrainProvider: await createWorldTerrainAsync()" per:
    //
    // https://github.com/CesiumGS/cesium-webpack-example/blob/23638ff7ce845a655c949de9a01e765c91ee94ba/webpack-5/src/index.js#L17
  };

  if (!useBingImagery) {
    // Use Sentinel-2 imagery. See:
    //
    //   * https://sandcastle.cesium.com/?src=Sentinel-2.html
    //   * https://cesium.com/learn/ion/optimizing-quotas/
    options.baseLayer = ImageryLayer.fromProviderAsync(
      IonImageryProvider.fromAssetId(3954),
    );
  }

  return options;
}

/**
 * Configures the viewer's clock and timeline to run from startTime to stopTime, starting at currentTime.
 *
 * stopTime must be after startTime, since Cesium's Timeline.zoomTo() throws otherwise.
 */
export function configureViewer(
  viewer: Viewer,
  startTime: JulianDate,
  stopTime: JulianDate,
  currentTime: JulianDate,
): void {
  viewer.clock.shouldAnimate = true;
  viewer.clock.startTime = startTime.clone();
  viewer.clock.stopTime = stopTime.clone();
  viewer.clock.currentTime = currentTime.clone();
  viewer.clock.clockRange = ClockRange.CLAMPED;
  viewer.timeline.zoomTo(startTime, stopTime);
}

export function createCesiumEntity(
  trajectory: Trajectory,
  airplaneIonResource: IonResource,
): Entity {
  const times = trajectory.positions.map((position) => position.time);
  const positions = trajectory.positions.map((position) =>
    Cartesian3.fromDegrees(
      position.longitude,
      position.latitude,
      position.altitude,
    ),
  );

  const positionProperty = new SampledPositionProperty();
  positionProperty.addSamples(times, positions);

  return new Entity({
    name: aircraftLabel(trajectory),
    // Show the aircraft from its first report through its final one, as TrajectoryCollection.latestPositionsAsOf()
    // does.
    availability: new TimeIntervalCollection([
      new TimeInterval({
        start: trajectory.earliestTime(),
        stop: trajectory.latestTime(),
      }),
    ]),
    position: positionProperty,
    model: { uri: airplaneIonResource },
    // Automatically compute the orientation from the position.
    orientation: new VelocityOrientationProperty(positionProperty),
  });
}

/**
 * Returns the label to show for the aircraft flying a trajectory: the aircraft's callsign or, if it has none, its ICAO
 * 24-bit address.
 */
export function aircraftLabel(trajectory: Trajectory): string {
  return trajectory.callsign ?? trajectory.icao24;
}

// A cache of formatNumber()'s Intl.NumberFormat instances, keyed by fractionDigits, for performance.
const numberFormats = new Map<number, Intl.NumberFormat>();

/**
 * Formats a number, showing a specified count of digits after the decimal point. As needed: rounds/right-pads with
 * zeroes; includes thousands separators.
 *
 * Uses U.S.-style decimal point and thousands separator.
 *
 * If undefined is passed, returns "—" (an em dash).
 *
 * @param value The number to format.
 * @param fractionDigits How many digits to show after the decimal point.
 */
export function formatNumber(
  value: number | undefined,
  fractionDigits: number,
): string {
  if (value === undefined) {
    return "—";
  }

  let numberFormat = numberFormats.get(fractionDigits);
  if (numberFormat === undefined) {
    numberFormat = new Intl.NumberFormat("en-US", {
      minimumFractionDigits: fractionDigits,
      maximumFractionDigits: fractionDigits,
      signDisplay: "negative", // omit the minus sign from a negative number that rounds to zero
    });
    numberFormats.set(fractionDigits, numberFormat);
  }

  return numberFormat.format(value);
}
