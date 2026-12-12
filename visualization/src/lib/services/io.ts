import { ApproachSegment } from "../model/ApproachSegment";
import { Trajectory } from "../model/Trajectory";
import { TrajectoryCollection } from "../model/TrajectoryCollection";
import { type TrajectoryCollectionData } from "../model/TrajectoryCollectionData";

/**
 * Construct a TrajectoryCollection instance.
 *
 * @param data The data to use in constructing the instance. Typically, a parse/import of file
 * "visualization/src/data.json".
 * @throws {Error} If data is empty (i.e., it contains no trajectories); or, if a trajectory in data contains no
 *                 positions.
 */
export function constructTrajectoryCollection(data: TrajectoryCollectionData) {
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
        time: positionData.time,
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
