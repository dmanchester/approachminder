package com.dmanchester.approachminder.modeling

import com.dmanchester.approachminder.positionreports.{AircraftCategory, Large}
import com.dmanchester.approachminder.testsupport.TestHelpers.significantFigures
import com.dmanchester.approachminder.testsupport.data.Airports.sfoData
import com.dmanchester.approachminder.testsupport.data.SFOConstructs.*
import com.dmanchester.approachminder.trajectories.Trajectory
import org.specs2.mutable.*

class TrajectoryTestingSpec extends Specification {

  "testForBestFits" should {

    // Against the 28L model, segment A-B is out of range, and segment B-C is within range; ApproachModelSpec covers
    // both.
    val trajectory = Trajectory.newOption(Seq(sfo28LApproachPointA, sfo28LApproachPointB, sfo28LApproachPointC), "abcd12", Some("LAU802"), Some(Large)).get
    val models = Seq(sfoRunway28LApproachModel)

    // The normalized Euclidean distance of segment B-C's fit.
    val fitDistance = ApproachModelsTester(models, 10_000).testForBestFit(sfo28LApproachPointB, sfo28LApproachPointC).get.deviation.normalizedEuclideanDistance

    "keep the trajectory's identifiers and positions, and give a fit only to a position whose segment fits a model" in {

      val tested = TrajectoryTesting.testForBestFits(models, trajectory, 10_000, 100.0)

      tested.icao24 mustEqual "abcd12"
      tested.callsign must beSome("LAU802")
      tested.category must beSome(Large: AircraftCategory)
      tested.positions.map(_._1) mustEqual trajectory.positions

      // Position A starts the trajectory, so it has no segment to test; segment A-B is out of the model's range.
      tested.positions(0)._2 must beNone
      tested.positions(1)._2 must beNone

      tested.positions(2)._2 must beSome { (fit: ModelFitWithDisplayFields) =>
        fit.modelFit.model mustEqual sfoRunway28LApproachModel
        fit.modelFit.distanceTestedAtInMeters mustEqual BigDecimal("2000.0")
        fit.modelFit.deviation.angleDevInDegrees must beCloseTo(30.776488 within significantFigures)

        // The distance from position C, the segment's later position, to 28L's threshold.
        fit.thresholdDistanceInMeters must beCloseTo(sfoCalculator.distanceInMeters(sfo28LApproachPointC, sfoData.thresholdCenter28L) within significantFigures)

        // The base of an isosceles triangle with 2,000 m legs (the distance tested at) and the angle deviation as its
        // apex angle: 2 * 2000 * sin(30.776488 deg / 2).
        fit.horizontalDevInMeters must beCloseTo(1061.43 within significantFigures)
      }
    }

    "keep a fit whose normalized Euclidean distance equals the maximum, and drop one that exceeds it" in {
      val testedAtMax = TrajectoryTesting.testForBestFits(models, trajectory, 10_000, fitDistance)
      val testedBelowMax = TrajectoryTesting.testForBestFits(models, trajectory, 10_000, Math.nextDown(fitDistance))

      testedAtMax.positions(2)._2 must beSome
      testedBelowMax.positions(2)._2 must beNone
    }

    "not test against a model whose runway threshold is farther than the maximum distance" in {
      // Position C is about 1,900 m from 28L's threshold.
      val tested = TrajectoryTesting.testForBestFits(models, trajectory, 1_500, 100.0)
      tested.positions.map(_._2) must contain(beNone).forall
    }
  }
}
