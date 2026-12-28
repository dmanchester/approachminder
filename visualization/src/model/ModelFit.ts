/**
 * Given a position that has been deemed part of an approach to a runway, a ModelFit provides information about how the
 * position fits a model of the runway's approaches: How far the aircraft is from the runway threshold, how much the
 * aircraft is deviating from the approach, etc.
 */
export class ModelFit {
  /**
   * Construct a ModelFit.
   *
   * @param airport The airport's ICAO code.
   * @param runway The runway's name (e.g., "28R").
   * @param thresholdDistance The aircraft's distance from the runway threshold, in meters.
   * @param verticalDeviation The aircraft's vertical deviation from the approach, in meters.
   * @param horizontalDeviation The aircraft's horizontal deviation from the approach, in meters.
   * @param stdDevs The aircraft's overall deviation from the approach, in standard deviations (a normalized Euclidean
   *                distance).
   */
  constructor(
    public readonly airport: string,
    public readonly runway: string,
    public readonly thresholdDistance: number,
    public readonly verticalDeviation: number,
    public readonly horizontalDeviation: number,
    public readonly stdDevs: number,
  ) {}
}
