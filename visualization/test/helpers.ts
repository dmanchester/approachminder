import { Trajectory } from "../src/lib/model/Trajectory";

/**
 * Constructs a Trajectory for testing. Callers pass only the properties they care about; the rest are defaulted. The
 * trajectory gets one position per entry in `times`, with placeholder values for everything but the time.
 */
export function constructTrajectory(options: {
  icao24?: string;
  callsign?: string;
  times?: Array<string>;
}): Trajectory {
  const icao24 = options.icao24 ?? "abc123";
  const callsign = options.callsign ?? null;
  const times = options.times ?? ["2026-01-01T00:00:00Z"];

  const positionTemplate = {
    longitude: 0,
    latitude: 0,
    altitude: 0,
    onGround: false,
    velocity: null,
    trueTrack: null,
    verticalRate: null,
    squawk: null,
    approachSegment: null,
  };

  const positionTemplates = times.map((time) => [time, positionTemplate]);

  return new Trajectory(
    icao24,
    callsign,
    null,
    Object.fromEntries(positionTemplates),
  );
}
