import { type ModelFit } from "./ModelFit";

import { type JulianDate } from "cesium";

/**
 * The PositionTemplate type facilitates the creation of Position instances.
 *
 * Position instances are generally created by the Trajectory constructor; specifically, when the constructor is
 * creating the Trajectory instance to which the Position instances will belong.
 *
 * This type provides the mechanism by which client code can supply information to the Trajectory constructor for
 * constructing Position instances.
 *
 * This type includes all Position fields *except* trajectory, which the Trajectory constructor provides. See Position
 * for each field's meaning and unit.
 */
export type PositionTemplate = {
  time: JulianDate;
  longitude: number;
  latitude: number;
  altitude: number;
  onGround: boolean;
  velocity: number | undefined;
  trueTrack: number | undefined;
  verticalRate: number | undefined;
  squawk: string | undefined;
  modelFit: ModelFit | undefined;
};
