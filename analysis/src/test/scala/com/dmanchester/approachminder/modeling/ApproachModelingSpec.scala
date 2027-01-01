package com.dmanchester.approachminder.modeling

import com.dmanchester.approachminder.geo.LongLatAlt
import com.dmanchester.approachminder.math.{AngleAndAltitude, PolarAngle}
import com.dmanchester.approachminder.testsupport.TestHelpers.{significantFigures, trajectoryFromPositions}
import com.dmanchester.approachminder.testsupport.data.Airports.{oak, sfo}
import com.dmanchester.approachminder.testsupport.data.SFOAndOAKConstructs.*
import org.specs2.mutable.*

class ApproachModelingSpec extends Specification {

  "meanAngleAndAltitude" should {

    val onePosition = Seq(
      AngleAndAltitude(PolarAngle.fromCompassDegrees(359.1), 14.1)
    )

    val threePositions = onePosition :++ Seq(
      AngleAndAltitude(PolarAngle.fromCompassDegrees(4.2), 16.2),
      AngleAndAltitude(PolarAngle.fromCompassDegrees(7.3), 24.3)
    )

    "handle a typical case" in {

      val meanAngleAndAltitude = ApproachModeling.meanAngleAndAltitude(threePositions).get

      meanAngleAndAltitude.angle.asCompassDegrees must beCloseTo(3.533899 within significantFigures)
      meanAngleAndAltitude.angleStdDevInDegrees must beCloseTo(4.140451 within significantFigures)
      meanAngleAndAltitude.altitudeInMeters must beCloseTo(18.2 within significantFigures)
      meanAngleAndAltitude.altitudeStdDevInMeters must beCloseTo(5.386093 within significantFigures)
      meanAngleAndAltitude.positionsCount mustEqual 3
    }

    "return None on insufficient positions" in {
      ApproachModeling.meanAngleAndAltitude(onePosition) must beNone
    }
  }

  "meanTrajectory" should {

    "calculate mean positions at all distances where at least two positions are available" in {

      // The three trajectories for this test are laid out as follows (format: angle, altitude),
      // giving rise to two mean positions (format: mean angle (angle variance), mean altitude
      // (altitude variance)):
      //
      // Distance    Traj. A     Traj. B     Traj. C            Mean Position        Positions
      // --------   ---------   ---------   ---------       ----------------------   ---------
      //   1.0      1.0, 10.0       X           X
      //   1.5      2.0, 12.0   3.0, 12.0       X      ==>  2.5 (0.5), 12.0 (0.0)        2
      //   2.0      3.0, 14.0   6.0, 16.0   9.0, 24.0       6.0 (9.0), 18.0 (28.0)       3
      //   2.5         X        9.0, 20.0       X

      val bd_1_0 = BigDecimal("1.0")  // "bd" = "BigDecimal"
      val bd_1_5 = BigDecimal("1.5")
      val bd_2_0 = BigDecimal("2.0")
      val bd_2_5 = BigDecimal("2.5")

      val trajectories = Seq(
        Map(bd_1_0 -> AngleAndAltitude(PolarAngle.fromCompassDegrees(1.0), 10.0), bd_1_5 -> AngleAndAltitude(PolarAngle.fromCompassDegrees(2.0), 12.0), bd_2_0 -> AngleAndAltitude(PolarAngle.fromCompassDegrees(3.0), 14.0)),
        Map(bd_1_5 -> AngleAndAltitude(PolarAngle.fromCompassDegrees(3.0), 12.0), bd_2_0 -> AngleAndAltitude(PolarAngle.fromCompassDegrees(6.0), 16.0), bd_2_5 -> AngleAndAltitude(PolarAngle.fromCompassDegrees(9.0), 20.0)),
        Map(bd_2_0 -> AngleAndAltitude(PolarAngle.fromCompassDegrees(9.0), 24.0))
      )

      val meanTrajectory = ApproachModeling.meanTrajectory(trajectories)

      meanTrajectory.size mustEqual 2

      meanTrajectory(bd_1_5).angle.asCompassDegrees must beCloseTo(2.5 within significantFigures)
      meanTrajectory(bd_1_5).angleStdDevInDegrees must beCloseTo(0.707107 within significantFigures)
      meanTrajectory(bd_1_5).altitudeInMeters must beCloseTo(12.0 within significantFigures)
      meanTrajectory(bd_1_5).altitudeStdDevInMeters must beCloseTo(0.0 within significantFigures)
      meanTrajectory(bd_1_5).positionsCount mustEqual 2

      meanTrajectory(bd_2_0).angle.asCompassDegrees must beCloseTo(6.0 within significantFigures)
      meanTrajectory(bd_2_0).angleStdDevInDegrees must beCloseTo(3.0 within significantFigures)
      meanTrajectory(bd_2_0).altitudeInMeters must beCloseTo(18.0 within significantFigures)
      meanTrajectory(bd_2_0).altitudeStdDevInMeters must beCloseTo(5.291503 within significantFigures)
      meanTrajectory(bd_2_0).positionsCount mustEqual 3
    }
  }

  "constructModels" should {

    val sfoRunway10L = sfo.getRunwayByName("10L")
    val oakRunway12 = oak.getRunwayByName("12")

    val intervalLengthInMeters = BigDecimal(100)

    // Each flight path lands on SFO's 10L and OAK's 12. The two match horizontally, and differ in altitude by 10 m.
    val lowerApproaches = approachesAndLandingsOnKToQ(0.0)
    val higherApproaches = approachesAndLandingsOnKToQ(10.0)

    "return no models for no approaches" in {
      ApproachModeling.constructModels(Seq.empty, intervalLengthInMeters) must empty
    }

    "construct one model per runway, from that runway's approaches only" in {

      val models = ApproachModeling.constructModels(lowerApproaches :++ higherApproaches, intervalLengthInMeters).toSeq

      models.map(_.runway) must containTheSameElementsAs(Seq(sfoRunway10L, oakRunway12))
      models.map(model => (model.runway, model.referencePoint)) must containTheSameElementsAs(Seq(
        (sfoRunway10L, sfoRunway10L.opposite.thresholdCenter),
        (oakRunway12, oakRunway12.opposite.thresholdCenter)
      ))

      val sfoModel = models.find(_.runway == sfoRunway10L).get
      val calculator = sfoRunway10L.geographicCalculator
      val referencePoint = sfoModel.referencePoint

      // The model has a mean position at every multiple of the interval length between the approach's nearest and
      // farthest positions (N and L).
      val nearestDistance = BigDecimal(calculator.distanceInMeters(pointN, referencePoint))
      val farthestDistance = BigDecimal(calculator.distanceInMeters(pointL, referencePoint))
      val expectedDistances = (intervalLengthInMeters to farthestDistance by intervalLengthInMeters).filter(_ >= nearestDistance).toSet
      sfoModel.meanTrajectory.keySet mustEqual expectedDistances

      // Each mean position averages one position from each of the two SFO approaches: the same angle, and altitudes 10 m
      // apart. So, there's no angle deviation; the altitude's sample standard deviation is 10 / sqrt(2).
      sfoModel.meanTrajectory.values.map(_.positionsCount).toSet mustEqual Set(2)
      sfoModel.meanTrajectory.values.map(_.angleStdDevInDegrees) must contain(beCloseTo(0.0, 1e-9)).forall
      sfoModel.meanTrajectory.values.map(_.altitudeStdDevInMeters) must contain(beCloseTo(7.071068 within significantFigures)).forall
    }

    "construct no model for a runway with only one approach" in {
      // A mean position needs at least two positions at its distance, and one approach provides only one.
      val approachesWithOneToOAK = lowerApproaches :++ higherApproaches.filter(_.runway == sfoRunway10L)
      val models = ApproachModeling.constructModels(approachesWithOneToOAK, intervalLengthInMeters).toSeq
      models.map(_.runway) mustEqual Seq(sfoRunway10L)
    }
  }

  /**
   * Extract the approaches and landings on SFO's 10L (positions L-M-N) and OAK's 12 (positions O-P-Q) from a copy of
   * the K-Q flight path whose altitudes are raised by an offset.
   */
  private def approachesAndLandingsOnKToQ(altitudeOffsetInMeters: Double): Seq[ApproachAndLanding[LongLatAlt]] = {
    val positions = Seq(pointK, pointL, pointM, pointN, pointO, pointP, pointQ).map { point =>
      point.copy(altitudeMeters = point.altitudeMeters + altitudeOffsetInMeters)
    }
    ApproachesAndLandingsExtraction.extract(trajectoryFromPositions(positions), runwaysAndReferencePoints)
  }
}