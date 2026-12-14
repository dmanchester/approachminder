import { TrajectoryEntityPairs } from "../src/lib/utils/TrajectoryEntityPairs";

import { Entity } from "cesium";

import { constructTrajectory } from "./helpers";

import { describe, expect, test } from "vitest";

const trajectoryA = constructTrajectory({ icao24: "foo" });
const trajectoryB = constructTrajectory({ icao24: "bar" });
const entityA = new Entity();
const entityB = new Entity();

const trajectoryEntityPairs = new TrajectoryEntityPairs([
  [trajectoryA, entityA],
  [trajectoryB, entityB],
]);

describe("constructor", () => {
  test("should throw if a trajectory appears in two pairs", () => {
    expect(() => {
      new TrajectoryEntityPairs([
        [trajectoryA, entityA],
        [trajectoryA, entityB],
      ]);
    }).toThrow();
  });

  test("should throw if an entity appears in two pairs", () => {
    expect(() => {
      new TrajectoryEntityPairs([
        [trajectoryA, entityA],
        [trajectoryB, entityA],
      ]);
    }).toThrow();
  });
});

describe("entities()", () => {
  test("should give the entities in the order of the pairs", () => {
    expect(trajectoryEntityPairs.entities()).toEqual([entityA, entityB]);
  });
});

describe("entityFor()", () => {
  test("should give the entity paired with a trajectory", () => {
    expect(trajectoryEntityPairs.entityFor(trajectoryB)).toBe(entityB);
  });

  test("should throw for a trajectory that isn't paired", () => {
    expect(() => {
      trajectoryEntityPairs.entityFor(constructTrajectory({}));
    }).toThrow();
  });
});

describe("trajectoryFor()", () => {
  test("should give the trajectory paired with an entity", () => {
    expect(trajectoryEntityPairs.trajectoryFor(entityB)).toBe(trajectoryB);
  });

  test("should return undefined for an entity that isn't paired", () => {
    expect(trajectoryEntityPairs.trajectoryFor(new Entity())).toBeUndefined();
  });

  test("should return undefined for undefined", () => {
    expect(trajectoryEntityPairs.trajectoryFor(undefined)).toBeUndefined();
  });
});
