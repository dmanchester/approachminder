import { TrajectoryCollection } from "../src/lib/model/TrajectoryCollection";

import { JulianDate } from "cesium";

import { constructTrajectory } from "./helpers";

import { describe, expect, test } from "vitest";

const trajectoryATime0 = "2026-01-02T00:01:01Z"; // earliest time of any trajectory
const trajectoryATime1 = "2026-01-02T00:01:06Z";
const trajectoryBTime0 = "2026-01-02T00:03:02Z";
const trajectoryBTime1 = "2026-01-02T00:03:08Z"; // latest time of any trajectory
const trajectoryCTime0 = "2026-01-02T00:01:10Z";
const trajectoryCTime1 = "2026-01-02T00:01:15Z";
const trajectoryDTime0 = "2026-01-02T00:01:30Z";
const trajectoryDTime1 = "2026-01-02T00:02:15Z";
const trajectoryETime0 = "2026-01-02T00:01:50Z";
const trajectoryETime1 = "2026-01-02T00:02:05Z";

const trajectoryA = constructTrajectory({
  icao24: "foo",
  times: [trajectoryATime0, trajectoryATime1],
});
const trajectoryB = constructTrajectory({
  icao24: "bar",
  times: [trajectoryBTime0, trajectoryBTime1],
});
const trajectoryC = constructTrajectory({
  icao24: "baz",
  times: [trajectoryCTime0, trajectoryCTime1],
});
const trajectoryD = constructTrajectory({
  icao24: "baz",
  times: [trajectoryDTime0, trajectoryDTime1],
});
const trajectoryE = constructTrajectory({
  icao24: "qux",
  times: [trajectoryETime0, trajectoryETime1],
});

const trajectoryCollection = new TrajectoryCollection([
  trajectoryA,
  trajectoryB,
  trajectoryC,
  trajectoryD,
  trajectoryE,
]);

describe("constructor", () => {
  test("should retain the ordering of the trajectories as supplied", () => {
    const icao24Values = trajectoryCollection.trajectories.map(
      (trajectory) => trajectory.icao24,
    );
    expect(icao24Values).toEqual(["foo", "bar", "baz", "baz", "qux"]);
  });

  test("should throw if it receives no Trajectory instances", () => {
    expect(() => {
      new TrajectoryCollection([]);
    }).toThrow();
  });

  test("should throw if two trajectories of the same aircraft overlap in time", () => {
    const overlappingTrajectory = constructTrajectory({
      icao24: "baz",
      times: [trajectoryCTime1, "2026-01-02T00:01:20Z"],
    }); // starts at the time trajectoryC ends
    expect(() => {
      new TrajectoryCollection([trajectoryC, overlappingTrajectory]);
    }).toThrow();
  });
});

describe("earliestTime()", () => {
  test("should give the earliest time of any trajectory", () => {
    expect(
      trajectoryCollection
        .earliestTime()
        .equals(JulianDate.fromIso8601(trajectoryATime0)),
    ).toBeTruthy();
  });
});

describe("latestTime()", () => {
  test("should give the latest time of any trajectory", () => {
    expect(
      trajectoryCollection
        .latestTime()
        .equals(JulianDate.fromIso8601(trajectoryBTime1)),
    ).toBeTruthy();
  });
});

describe("latestPositionsAsOf()", () => {
  // At this time: foo's trajectory has ended; bar's hasn't started; of baz's two, C has ended and D is in progress;
  // qux's is in progress.
  const latestPositions = trajectoryCollection.latestPositionsAsOf(
    JulianDate.fromIso8601("2026-01-02T00:02:00Z"),
  );

  function latestPositionsOf(icao24: string) {
    return latestPositions.filter(
      (position) => position.trajectory.icao24 === icao24,
    );
  }

  test("should include the latest position of an aircraft with a single trajectory in progress", () => {
    const positions = latestPositionsOf("qux");
    expect(positions.length).toBe(1);
    expect(
      positions[0].time.equals(JulianDate.fromIso8601(trajectoryETime0)),
    ).toBeTruthy();
  });

  test("should include the latest position of the trajectory in progress of an aircraft with several", () => {
    const positions = latestPositionsOf("baz");
    expect(positions.length).toBe(1);
    expect(
      positions[0].time.equals(JulianDate.fromIso8601(trajectoryDTime0)),
    ).toBeTruthy();
  });

  test("should not include an aircraft whose trajectory has ended", () => {
    expect(latestPositionsOf("foo").length).toBe(0);
  });

  test("should not include an aircraft whose trajectory hasn't started", () => {
    expect(latestPositionsOf("bar").length).toBe(0);
  });
});
