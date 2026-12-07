import { type Position } from "./Position";

/**
 * Wraps a Position and adds UI-oriented fields: a label for the aircraft (see aircraftLabel() in ui.ts) and the age of
 * the position (relative to a current point in time).
 */
export type PositionWrapper = {
  position: Position;
  aircraftLabel: string;
  ageSecs: number;
};
