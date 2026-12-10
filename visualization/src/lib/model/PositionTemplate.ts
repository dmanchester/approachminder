import { type ApproachSegment } from "./ApproachSegment";

/**
 * The PositionTemplate type facilitates the creation of Position instances.
 *
 * Position instances are generally created by the Trajectory constructor; specifically, when the constructor is
 * creating the Trajectory instance to which the Position instances will belong.
 *
 * This type provides the mechanism by which client code can supply information to the Trajectory constructor for
 * constructing Position instances.
 *
 * This type includes all Position fields *except* trajectory, which the Trajectory constructor provides.
 *
 * Each field here has the same type as its Position counterpart, with the exception of time: here, it is an ISO-8601
 * value as a string; there, it is a JulianDate.
 */
export type PositionTemplate = {
  time: string;
  longitude: number;
  latitude: number;
  altitude: number;
  onGround: boolean;
  velocity: number | null;
  trueTrack: number | null;
  verticalRate: number | null;
  squawk: string | null;
  approachSegment: ApproachSegment | null;
};
