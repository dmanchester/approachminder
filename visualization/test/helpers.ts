import { Trajectory } from "../src/model/Trajectory";

import { JulianDate } from "cesium";

/**
 * Constructs a Trajectory for testing. Callers pass only the properties they care about; the rest are defaulted. The
 * trajectory gets one position per entry in times (by default, two), with placeholder values for everything but the
 * time.
 */
export function constructTrajectory(options: {
  icao24?: string;
  callsign?: string;
  times?: Array<string>;
}): Trajectory {
  const icao24 = options.icao24 ?? "abc123";
  const times = options.times ?? [
    "2026-01-01T00:00:00Z",
    "2026-01-01T00:00:10Z",
  ];

  const positionTemplates = times.map((time) => ({
    time: JulianDate.fromIso8601(time),
    longitude: 0,
    latitude: 0,
    altitude: 0,
    onGround: false,
    velocity: undefined,
    trueTrack: undefined,
    verticalRate: undefined,
    squawk: undefined,
    approachSegment: undefined,
  }));

  return new Trajectory(icao24, options.callsign, undefined, positionTemplates);
}
