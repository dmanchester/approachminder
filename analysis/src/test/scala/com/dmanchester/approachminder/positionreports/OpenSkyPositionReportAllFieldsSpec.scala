package com.dmanchester.approachminder.positionreports

import org.specs2.mutable.*

class OpenSkyPositionReportAllFieldsSpec extends Specification {

  private val vector = OpenSkyVector(
    "abcd12",
    Some("LAU802"),
    "United States",
    Some(1668315955),
    1668315956,
    Some(-122.2671),
    Some(37.3897),
    Some(1767.84),
    false,
    Some(131.95),
    Some(93.58),
    Some(-0.33),
    Some(1783.08),
    Some("3757"),
    false,
    ADSB,
    Light
  )

  "fromVector" should {

    "carry over every field of a vector that has all of them" in {
      OpenSkyPositionReportAllFields.fromVector(vector) must beSome(OpenSkyPositionReportAllFields(
        "abcd12",
        Some("LAU802"),
        "United States",
        1668315955,
        1668315956,
        -122.2671,
        37.3897,
        Some(1767.84),
        false,
        Some(131.95),
        Some(93.58),
        Some(-0.33),
        1783.08,
        Some("3757"),
        false,
        ADSB,
        Light
      ))
    }

    "accept a vector that lacks all of the optional fields" in {
      val vectorWithoutOptionalFields = vector.copy(
        callsign = None,
        baroAltitude = None,
        velocity = None,
        trueTrack = None,
        verticalRate = None,
        squawk = None
      )

      OpenSkyPositionReportAllFields.fromVector(vectorWithoutOptionalFields) must beSome
    }

    "reject a vector that lacks timePosition" in {
      OpenSkyPositionReportAllFields.fromVector(vector.copy(timePosition = None)) must beNone
    }

    "reject a vector that lacks longitude" in {
      OpenSkyPositionReportAllFields.fromVector(vector.copy(longitude = None)) must beNone
    }

    "reject a vector that lacks latitude" in {
      OpenSkyPositionReportAllFields.fromVector(vector.copy(latitude = None)) must beNone
    }

    "reject a vector that lacks geoAltitude" in {
      OpenSkyPositionReportAllFields.fromVector(vector.copy(geoAltitude = None)) must beNone
    }
  }
}
