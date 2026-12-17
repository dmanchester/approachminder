import { ApproachSegment } from "./ApproachSegment";
import { Trajectory } from "./Trajectory";
import { TrajectoryCollection } from "./TrajectoryCollection";

import { JulianDate } from "cesium";

/**
 * The TrajectoryCollectionData type facilitates the creation of TrajectoryCollection instances.
 *
 * Its structure matches that of file "visualization/src/data.json" upon parsing.
 *
 * The intent is that code handling that data upon parsing/import will apply this type to it for
 * toTrajectoryCollection() (below) to build a TrajectoryCollection instance.
 *
 * Since JSON has no undefined, this type uses null for "no value"; toTrajectoryCollection() converts it to undefined.
 */
export type TrajectoryCollectionData = Array<{
  icao24: string;
  callsign: string | null;
  category: string | null;
  positions: Array<{
    time: string /* ISO-8601 */;
    longitude: number;
    latitude: number;
    altitude: number;
    onGround: boolean;
    velocity: number | null;
    trueTrack: number | null;
    verticalRate: number | null;
    squawk: string | null;
    approachSegment: {
      airport: string;
      threshold: string;
      thresholdDistanceMeters: number;
      verticalDevMeters: number;
      horizontalDevMeters: number;
      normalizedEuclideanDistance: number;
    } | null;
  }>;
}>;

/**
 * Convert data to a TrajectoryCollection instance.
 *
 * Skips any trajectory in the data with fewer than Trajectory.minPositions positions, logging a warning for each.
 *
 * @param data The data to use in constructing the instance. Typically, a parse/import of file
 *             "visualization/src/data.json".
 * @throws {Error} If data contains no trajectory with at least Trajectory.minPositions positions (including if data is
 *                 empty); or, if a trajectory in data contains two or more positions with the same time.
 */
export function toTrajectoryCollection(data: TrajectoryCollectionData) {
  const usableData = data.filter((trajectoryData) => {
    const positionCount = trajectoryData.positions.length;
    if (positionCount < Trajectory.minPositions) {
      console.warn(
        `Skipping trajectory ${trajectoryData.icao24}: it has ${positionCount} position(s), but a trajectory needs at least ${Trajectory.minPositions}.`,
      );
      return false;
    }
    return true;
  });

  if (usableData.length === 0) {
    throw new Error(
      `data must contain at least one trajectory with at least ${Trajectory.minPositions} positions!`,
    );
  }

  const trajectories = usableData.map((trajectoryData) => {
    const positionTemplates = trajectoryData.positions.map((positionData) => {
      const approachSegmentData = positionData.approachSegment;
      const approachSegment = approachSegmentData
        ? new ApproachSegment(
            approachSegmentData.airport,
            approachSegmentData.threshold,
            approachSegmentData.thresholdDistanceMeters,
            approachSegmentData.verticalDevMeters,
            approachSegmentData.horizontalDevMeters,
            approachSegmentData.normalizedEuclideanDistance,
          )
        : undefined;

      return {
        time: JulianDate.fromIso8601(positionData.time),
        longitude: positionData.longitude,
        latitude: positionData.latitude,
        altitude: positionData.altitude,
        onGround: positionData.onGround,
        velocity: positionData.velocity ?? undefined,
        trueTrack: positionData.trueTrack ?? undefined,
        verticalRate: positionData.verticalRate ?? undefined,
        squawk: positionData.squawk ?? undefined,
        approachSegment,
      };
    });

    return new Trajectory(
      trajectoryData.icao24,
      trajectoryData.callsign ?? undefined,
      trajectoryData.category ?? undefined,
      positionTemplates,
    );
  });

  return new TrajectoryCollection(trajectories);
}
