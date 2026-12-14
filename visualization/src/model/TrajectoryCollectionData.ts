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
 * @param data The data to use in constructing the instance. Typically, a parse/import of file
 *             "visualization/src/data.json".
 * @throws {Error} If data is empty (i.e., it contains no trajectories); or, if a trajectory in data contains no
 *                 positions, or two or more positions with the same time.
 */
export function toTrajectoryCollection(data: TrajectoryCollectionData) {
  const trajectories = data.map((trajectoryData) => {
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
        : null;

      return {
        time: JulianDate.fromIso8601(positionData.time),
        longitude: positionData.longitude,
        latitude: positionData.latitude,
        altitude: positionData.altitude,
        onGround: positionData.onGround,
        velocity: positionData.velocity,
        trueTrack: positionData.trueTrack,
        verticalRate: positionData.verticalRate,
        squawk: positionData.squawk,
        approachSegment,
      };
    });

    return new Trajectory(
      trajectoryData.icao24,
      trajectoryData.callsign,
      trajectoryData.category,
      positionTemplates,
    );
  });

  return new TrajectoryCollection(trajectories);
}
