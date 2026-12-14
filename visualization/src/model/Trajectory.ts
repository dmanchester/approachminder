import { Position } from "./Position";
import { type PositionTemplate } from "./PositionTemplate";

import { JulianDate } from "cesium";

/**
 * A trajectory of an aircraft. Includes a time-ordered array of positions.
 *
 * The array is guaranteed to contain:
 *   * at least one position; and
 *   * no positions that share the same time.
 */
export class Trajectory {
  readonly icao24: string;
  readonly callsign: string | undefined;
  readonly category: string | undefined;
  readonly positions: Array<Position>;

  /**
   * Construct a Trajectory.
   *
   * (For more information on the icao24, callsign, and category parameters below, see
   * https://openskynetwork.github.io/opensky-api/rest.html.)
   *
   * @param icao24 The 24-bit ICAO address (in hex form) of the transponder of the aircraft that flew the trajectory.
   * @param callsign The callsign the aircraft used.
   * @param category The aircraft's category. Is a simple toString() of the Scala AircraftCategory class, so values have
   *                 a trailing dollar sign (e.g., "Heavy$", "Small$").
   * @param positionTemplates The PositionTemplate values to use in constructing the Trajectory's Position instances.
   *                          Must contain at least one entry, and must not contain two or more entries with the same
   *                          time.
   * @throws {Error} If positionTemplates is empty, or if two or more of its entries have the same time.
   */
  constructor(
    icao24: string,
    callsign: string | undefined,
    category: string | undefined,
    positionTemplates: Array<PositionTemplate>,
  ) {
    if (positionTemplates.length === 0) {
      throw new Error("positionTemplates must not be empty!");
    }

    this.icao24 = icao24;
    this.callsign = callsign;
    this.category = category;

    const positions = positionTemplates.map(
      (template) =>
        new Position(this /* Trajectory being constructed */, template),
    );

    positions.sort((a, b) => JulianDate.compare(a.time, b.time));

    for (let i = 1; i < positions.length; i++) {
      if (JulianDate.equals(positions[i - 1].time, positions[i].time)) {
        const time = JulianDate.toIso8601(positions[i].time);
        throw new Error(
          `positionTemplates must not contain two or more entries with the same time (${time})!`,
        );
      }
    }

    this.positions = positions;
  }

  /**
   * The time of the earliest position.
   */
  earliestTime(): JulianDate {
    return this.positions[0].time;
  }

  /**
   * The time of the latest position.
   */
  latestTime(): JulianDate {
    return this.positions.at(-1)!.time;
  }

  /**
   * Get the latest position of this trajectory as of a time: the latest position at or before it. If the trajectory
   * isn't in progress at that time (i.e., the time is before the earliest position or after the latest one), return
   * undefined.
   *
   * @param time The time.
   */
  latestPositionAsOf(time: JulianDate): Position | undefined {
    if (JulianDate.greaterThan(time, this.latestTime())) {
      return undefined;
    }

    // If time is before the earliest position, findLast() finds nothing and returns undefined.
    return this.positions.findLast((position) =>
      JulianDate.lessThanOrEquals(position.time, time),
    );
  }
}
