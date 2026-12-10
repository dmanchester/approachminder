import { ApproachSegment } from "../model/ApproachSegment";
import { Trajectory } from "../model/Trajectory";
import { TrajectoryCollection } from "../model/TrajectoryCollection";
import { type TrajectoryCollectionTemplate } from "../model/TrajectoryCollectionTemplate";

/**
 * Construct a TrajectoryCollection instance.
 *
 * @param template The data to use in constructing the instance. Typically, a parse/import of file
 * "visualization/src/data.json".
 * @throws {Error} If template is empty (i.e., it contains no trajectories); or, if a trajectory in the template
 *                 contains no positions.
 */
export function constructTrajectoryCollection(
  template: TrajectoryCollectionTemplate,
) {
  const trajectories = template.map((trajectoryTemplatePart) => {
    const positionTemplates = trajectoryTemplatePart.positions.map(
      (positionTemplatePart) => {
        const approachSegmentTemplatePart =
          positionTemplatePart.approachSegment;
        const approachSegment = approachSegmentTemplatePart
          ? new ApproachSegment(
              approachSegmentTemplatePart.airport,
              approachSegmentTemplatePart.threshold,
              approachSegmentTemplatePart.thresholdDistanceMeters,
              approachSegmentTemplatePart.verticalDevMeters,
              approachSegmentTemplatePart.horizontalDevMeters,
              approachSegmentTemplatePart.normalizedEuclideanDistance,
            )
          : null;

        return {
          time: positionTemplatePart.time,
          longitude: positionTemplatePart.longitude,
          latitude: positionTemplatePart.latitude,
          altitude: positionTemplatePart.altitude,
          onGround: positionTemplatePart.onGround,
          velocity: positionTemplatePart.velocity,
          trueTrack: positionTemplatePart.trueTrack,
          verticalRate: positionTemplatePart.verticalRate,
          squawk: positionTemplatePart.squawk,
          approachSegment,
        };
      },
    );

    return new Trajectory(
      trajectoryTemplatePart.icao24,
      trajectoryTemplatePart.callsign,
      trajectoryTemplatePart.category,
      positionTemplates,
    );
  });

  return new TrajectoryCollection(trajectories);
}
