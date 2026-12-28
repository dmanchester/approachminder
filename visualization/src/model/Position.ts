import { type ModelFit } from "./ModelFit";
import { type PositionTemplate } from "./PositionTemplate";
import { Trajectory } from "./Trajectory";

import { JulianDate } from "cesium";

/**
 * A position of an aircraft at a point in time. Includes a reference to the Trajectory to which it belongs.
 *
 * If the position has been deemed part of an approach to a runway, also includes a ModelFit.
 */
export class Position {
  /** The trajectory this position belongs to. */
  readonly trajectory: Trajectory;

  /** The time of the position. */
  readonly time: JulianDate;

  /** The longitude, in degrees. */
  readonly longitude: number;

  /** The latitude, in degrees. */
  readonly latitude: number;

  /**
   * The geometric altitude (OpenSky's geoAltitude), in meters. It's height above the WGS 84 ellipsoid, not above mean
   * sea level.
   */
  readonly altitude: number;

  /** Whether the position came from a surface position report: that is, whether the aircraft was on the ground. */
  readonly onGround: boolean;

  /** The speed over the ground, in meters per second. */
  readonly velocity: number | undefined;

  /** The track over the ground, in degrees clockwise from true north (north is 0). */
  readonly trueTrack: number | undefined;

  /** The vertical rate, in meters per second. Positive when climbing, negative when descending. */
  readonly verticalRate: number | undefined;

  /** The transponder code (e.g., "1200"). */
  readonly squawk: string | undefined;

  /**
   * If the position has been deemed part of an approach to a runway, how it fits a model of that runway's approaches.
   */
  readonly modelFit: ModelFit | undefined;

  constructor(trajectory: Trajectory, template: PositionTemplate) {
    this.trajectory = trajectory;
    this.time = template.time;
    this.longitude = template.longitude;
    this.latitude = template.latitude;
    this.altitude = template.altitude;
    this.onGround = template.onGround;
    this.velocity = template.velocity;
    this.trueTrack = template.trueTrack;
    this.verticalRate = template.verticalRate;
    this.squawk = template.squawk;
    this.modelFit = template.modelFit;
  }
}
