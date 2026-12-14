import { type Position } from "./Position";
import { type Trajectory } from "./Trajectory";

import { groupBy, maxBy, minBy } from "lodash";
import { JulianDate } from "cesium";

/**
 * An ordered collection of trajectories. Offers methods for querying across the trajectories.
 *
 * Is guaranteed to contain:
 *   * at least one trajectory; and
 *   * no two or more trajectories of the same aircraft (i.e., with the same icao24) that overlap in time.
 */
export class TrajectoryCollection {
  readonly trajectories: Array<Trajectory>;

  /**
   * Construct a TrajectoryCollection, retaining the trajectories' supplied order.
   *
   * @param trajectories The Trajectory instances to include. Must contain at least one, and must not contain two or
   *                     more trajectories of the same aircraft that overlap in time (including where one ends at the
   *                     time the other starts).
   * @throws {Error} If trajectories is empty, or if two or more of its trajectories of the same aircraft overlap in
   *                 time.
   */
  constructor(trajectories: Array<Trajectory>) {
    if (trajectories.length === 0) {
      throw new Error("trajectories must not be empty!");
    }

    const trajectoriesGroupedByAircraft = groupBy(
      trajectories,
      (trajectory) => trajectory.icao24,
    );
    for (const trajectoriesOneAircraft of Object.values(
      trajectoriesGroupedByAircraft,
    )) {
      const sorted = [...trajectoriesOneAircraft].sort((a, b) =>
        JulianDate.compare(a.earliestTime(), b.earliestTime()),
      );
      for (let i = 1; i < sorted.length; i++) {
        if (
          JulianDate.greaterThanOrEquals(
            sorted[i - 1].latestTime(),
            sorted[i].earliestTime(),
          )
        ) {
          throw new Error(
            `trajectories must not contain two or more trajectories of the same aircraft that overlap in time (icao24 ${sorted[i].icao24})!`,
          );
        }
      }
    }

    this.trajectories = trajectories;
  }

  /**
   * The time of the earliest position of any trajectory.
   */
  earliestTime(): JulianDate {
    const earliestTimeOfEachTrajectory = this.trajectories.map((trajectory) =>
      trajectory.earliestTime(),
    );
    return minBy(earliestTimeOfEachTrajectory, (time) =>
      JulianDate.totalDays(time),
    )!; // totalDays includes whole and fractional days
  }

  /**
   * The time of the latest position of any trajectory.
   */
  latestTime(): JulianDate {
    const latestTimeOfEachTrajectory = this.trajectories.map((trajectory) =>
      trajectory.latestTime(),
    );
    return maxBy(latestTimeOfEachTrajectory, (time) =>
      JulianDate.totalDays(time),
    )!;
  }

  /**
   * Get the latest positions as of a time, one per aircraft.
   *
   * An aircraft is included only if it has a trajectory in progress at that time (i.e., the time is at or after the
   * trajectory's earliest position and at or before its latest one). So an aircraft is included from its first report
   * through its final one, and not after.
   *
   * Since an aircraft's trajectories don't overlap in time, at most one of them is in progress at that time, so the
   * result contains at most one position per aircraft.
   *
   * This method offers no guarantees around the sortedness of the returned array. It is acceptable for calling code to
   * sort it (and even expected), but it should *not* mutate elements of the array.
   *
   * @param time The time.
   */
  latestPositionsAsOf(time: JulianDate): Array<Position> {
    // For each trajectory in progress at time, find the latest position as of time.
    return this.trajectories
      .map((trajectory) => trajectory.latestPositionAsOf(time))
      .filter((position) => position !== undefined);
  }
}
