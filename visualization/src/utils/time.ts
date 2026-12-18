import { JulianDate } from "cesium";

/**
 * Converts a time to whole seconds since the epoch (see
 * https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Date/getTime), rounding down.
 *
 * @param time The time to convert.
 */
export function toWholeSecs(time: JulianDate): number {
  return Math.floor(JulianDate.toDate(time).getTime() / 1000);
}

/**
 * Converts whole seconds since the epoch to a time. The inverse of toWholeSecs(), for a time on a whole second.
 *
 * @param secs Whole seconds since the epoch.
 */
export function fromWholeSecs(secs: number): JulianDate {
  return JulianDate.fromDate(new Date(secs * 1000));
}
