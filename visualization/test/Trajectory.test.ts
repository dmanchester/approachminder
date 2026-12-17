import { Trajectory } from "../src/model/Trajectory";

import { JulianDate } from "cesium";

import { constructTrajectory } from "./helpers";

import { describe, expect, test } from "vitest";

// basicTrajectory, used by many of the tests in this file, has three positions in a 30-second time window from
// 00:01:01Z - 00:01:31Z on 2026-01-01.
//
// The positions are intentionally passed in non-chronological order (time1, time2, time0). This facilitates the test,
// "constructor should time-order its Positions".

const time0 = "2026-01-01T00:01:01Z";
const time1 = "2026-01-01T00:01:06Z";
const time2 = "2026-01-01T00:01:31Z";

const time0AsJulianDate = JulianDate.fromIso8601(time0);
const time1AsJulianDate = JulianDate.fromIso8601(time1);
const time2AsJulianDate = JulianDate.fromIso8601(time2);

const basicTrajectory = constructTrajectory({ times: [time1, time2, time0] });

describe("constructor", () => {
  test("should populate its Positions with a reference to itself", () => {
    expect(basicTrajectory.positions[0].trajectory).toBe(basicTrajectory);
  });

  test("should time-order its Positions", () => {
    expect(
      basicTrajectory.positions[0].time.equals(time0AsJulianDate),
    ).toBeTruthy();
    expect(
      basicTrajectory.positions[1].time.equals(time1AsJulianDate),
    ).toBeTruthy();
    expect(
      basicTrajectory.positions[2].time.equals(time2AsJulianDate),
    ).toBeTruthy();
  });

  test("should throw if it receives no PositionTemplate instances", () => {
    expect(() => {
      new Trajectory("foo", undefined, undefined, []);
    }).toThrow();
  });

  test("should throw if it receives only one PositionTemplate instance", () => {
    expect(() => {
      constructTrajectory({ times: [time0] });
    }).toThrow();
  });

  test("should throw if two PositionTemplate instances have the same time", () => {
    expect(() => {
      // Different strings, same time
      constructTrajectory({ times: [time0, "2026-01-01T00:01:01.000Z"] });
    }).toThrow();
  });
});

describe("earliestTime()", () => {
  test("should give the earliest time", () => {
    expect(
      basicTrajectory.earliestTime().equals(time0AsJulianDate),
    ).toBeTruthy();
  });
});

describe("latestTime()", () => {
  test("should give the latest time", () => {
    expect(basicTrajectory.latestTime().equals(time2AsJulianDate)).toBeTruthy();
  });
});

describe("latestPositionAsOf()", () => {
  test("should return undefined for a time before the earliest Position", () => {
    const position = basicTrajectory.latestPositionAsOf(
      JulianDate.fromIso8601("2026-01-01T00:01:00Z"),
    );
    expect(position).toBeUndefined();
  });

  test("should return the earliest Position for its own time", () => {
    const position = basicTrajectory.latestPositionAsOf(time0AsJulianDate);
    expect(position!.time.equals(time0AsJulianDate)).toBeTruthy();
  });

  test("should return the latest Position before a time between Positions", () => {
    const position = basicTrajectory.latestPositionAsOf(
      JulianDate.fromIso8601("2026-01-01T00:01:11Z"),
    ); // between time1 and time2
    expect(position!.time.equals(time1AsJulianDate)).toBeTruthy();
  });

  test("should return the latest Position for its own time", () => {
    const position = basicTrajectory.latestPositionAsOf(time2AsJulianDate);
    expect(position!.time.equals(time2AsJulianDate)).toBeTruthy();
  });

  test("should return undefined for a time after the latest Position", () => {
    const position = basicTrajectory.latestPositionAsOf(
      JulianDate.fromIso8601("2026-01-01T00:01:32Z"),
    ); // one second after time2
    expect(position).toBeUndefined();
  });
});
