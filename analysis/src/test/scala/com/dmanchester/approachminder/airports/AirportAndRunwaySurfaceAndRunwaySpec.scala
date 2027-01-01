package com.dmanchester.approachminder.airports

import com.dmanchester.approachminder.geo.LongLat
import com.dmanchester.approachminder.testsupport.TestHelpers.{beCloseInTwoDimensionsTo, significantFigures}
import com.dmanchester.approachminder.testsupport.data.Airports.{sfo, sfoData}
import com.dmanchester.approachminder.testsupport.data.SFOConstructs.*
import org.specs2.mutable.*

class AirportAndRunwaySurfaceAndRunwaySpec extends Specification {

  private val sfoRunway28L = sfo.getRunwayByName("28L")

  "constructors/'apply' pseudo-constructors of Airport/RunwaySurface/Runway" should {

    "process the RunwaySurfaceTemplates in order and correctly assign runway thresholds' left and right points" in {
      sfo.runways(6).name mustEqual "10R"
      sfo.runways(6).thresholdLeft must beCloseInTwoDimensionsTo(sfoThresholdLeft10R, significantFigures)
      sfo.runways(6).thresholdRight must beCloseInTwoDimensionsTo(sfoThresholdRight10R, significantFigures)

      sfo.runways(7).name mustEqual "28L"
      sfo.runways(7).thresholdLeft must beCloseInTwoDimensionsTo(sfoThresholdLeft28L, significantFigures)
      sfo.runways(7).thresholdRight must beCloseInTwoDimensionsTo(sfoThresholdRight28L, significantFigures)
    }

    "throw on non-unique runway names (same RunwaySurfaceTemplate)" in {
      Airport("KBAD", LongLat(0.0, 0.0), Seq(
        RunwaySurfaceTemplate(50, "01L", LongLat(1.0, 0.0), "01L", LongLat(2.0, 0.0))
      )) must throwAn[IllegalArgumentException]
    }

    "throw on non-unique runway names (different RunwaySurfaceTemplate)" in {
      Airport("KBAD", LongLat(0.0, 0.0), Seq(
        RunwaySurfaceTemplate(50, "01L", LongLat(1.0, 0.0), "19R", LongLat(2.0, 0.0)),
        RunwaySurfaceTemplate(50, "20R", LongLat(3.0, 0.0), "01L", LongLat(4.0, 0.0))
      )) must throwAn[IllegalArgumentException]
    }
  }

  "Airport.getRunwayByName" should {
    "find a runway that exists" in {
      sfo.getRunwayByName("10R") must not(throwAn[Exception])
    }

    "handle a runway that doesn't exist" in {
      sfo.getRunwayByName("999") must throwA[NoSuchElementException]
    }
  }

  "RunwaySurface.contains" should {
    "confirm a point is on the runway surface" in {
      sfoRunway28L.surface.contains(sfoPointB) must beTrue
    }

    "confirm a point is not on the runway surface" in {
      sfoRunway28L.surface.contains(sfoPointA) must beFalse
    }
  }

  "Runway.testForInboundThresholdCrossing" should {

    "handle a flight segment that crosses inbound" in {

      val flightSegment = (sfoPointA, sfoPointB)
      val inboundCrossingPoint = sfoRunway28L.testForInboundThresholdCrossing(flightSegment)
      inboundCrossingPoint must beSome

      val point = inboundCrossingPoint.get._1
      val percentageFromSegStartToSegEnd = inboundCrossingPoint.get._2

      point must beCloseInTwoDimensionsTo(sfoPointF, significantFigures)
      percentageFromSegStartToSegEnd must beCloseTo(0.347885 within significantFigures)  // See GeographicCalculatorSpec for source of this value.
    }

    "handle a flight segment that crosses outbound" in {
      val flightSegment = (sfoPointB, sfoPointA)
      sfoRunway28L.testForInboundThresholdCrossing(flightSegment) must beNone
    }

    "consider as 'not crossing' a flight segment entirely within the boundaries of the runway surface" in {
      val flightSegment = (sfoPointB, sfoPointE)
      sfoRunway28L.testForInboundThresholdCrossing(flightSegment) must beNone
    }

    "consider as 'not crossing' a flight segment that crosses inbound but ends outside the runway surface (a real-world case would be, aircraft clips corner of runway surface at altitude)" in {
      val flightSegment = (sfoPointA, sfoPointD)
      sfoRunway28L.testForInboundThresholdCrossing(flightSegment) must beNone
    }
  }

  "Runway.distanceInMetersToThresholdCenter" should {

    "return 0 for the threshold center itself" in {
      sfoRunway28L.distanceInMetersToThresholdCenter(sfoData.thresholdCenter28L) must beCloseTo(0.0, 1e-6)
    }

    "measure a point's distance from the threshold center" in {
      val runwayLength = sfoCalculator.distanceInMeters(sfoData.thresholdCenter28L, sfoData.thresholdCenter10R)
      sfoRunway28L.distanceInMetersToThresholdCenter(sfoData.thresholdCenter10R) must beCloseTo(runwayLength within significantFigures)
    }
  }

  "Runway.pointOnRunwayCenterline" should {

    "return the appropriate point" in {
      val point = sfoRunway28L.pointAlongRunwayCenterline(0.25)
      // Confirmed the following point's correctness visually, with online map.
      point must beCloseInTwoDimensionsTo(LongLat(-122.367037, 37.615358), significantFigures)
    }
  }
}
