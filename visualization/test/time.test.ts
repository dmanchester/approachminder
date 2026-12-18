import { fromWholeSecs, toWholeSecs } from "../src/utils/time";

import { JulianDate } from "cesium";

import { describe, expect, test } from "vitest";

// 2026-01-01T00:00:00Z, in seconds since the epoch.
const startOf2026Secs = 1767225600;

describe("toWholeSecs()", () => {
  test("should convert a time on a whole second", () => {
    expect(toWholeSecs(JulianDate.fromIso8601("2026-01-01T00:00:12Z"))).toBe(
      startOf2026Secs + 12,
    );
  });

  test("should round a time down to the whole second", () => {
    expect(toWholeSecs(JulianDate.fromIso8601("2026-01-01T00:00:12.9Z"))).toBe(
      startOf2026Secs + 12,
    );
  });
});

describe("fromWholeSecs()", () => {
  test("should convert whole seconds to a time", () => {
    expect(
      fromWholeSecs(startOf2026Secs + 12).equals(
        JulianDate.fromIso8601("2026-01-01T00:00:12Z"),
      ),
    ).toBe(true);
  });
});
