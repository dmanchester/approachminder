package com.dmanchester.approachminder.trajectories

import com.dmanchester.approachminder.geo.{LongLat, LongLatAlt}
import com.dmanchester.approachminder.testsupport.TestHelpers.{significantFigures, trajectoryFromPositions}
import com.dmanchester.approachminder.testsupport.data.Airports.sfoData
import com.dmanchester.approachminder.testsupport.data.SFOConstructs.*
import com.dmanchester.approachminder.trajectories.TrajectoryUtils.{continuouslyNearingSegmentsEndingAt, continuouslyNearingSegmentsStartingAt}
import org.specs2.mutable.*

class TrajectoryUtilsSpec extends Specification {

  // Tests in this file rely on the seven-point trajectory from point A to point G and reference points X and Y, with
  // the points positioned as follows:
  //
  //             X
  //
  //             G
  //            /
  //           F
  //          /
  // A       E
  //  \     /
  //   B   D
  //    \ /
  //     C
  //
  //     Y

  private val pointA = LongLat(-122, 38)
  private val pointB = LongLat(-121, 37)
  private val pointC = LongLat(-120, 36)
  private val pointD = LongLat(-119, 37)
  private val pointE = LongLat(-118, 38)
  private val pointF = LongLat(-117, 39)
  private val pointG = LongLat(-116, 40)

  private val segmentIndexAB = 0
  private val segmentIndexBC = 1
  private val segmentIndexCD = 2
  private val segmentIndexDE = 3
  private val segmentIndexEF = 4

  private val pointX = LongLat(-116, 41)
  private val pointY = LongLat(-120, 35)

  private val trajectory = trajectoryFromPositions(Seq(pointA, pointB, pointC, pointD, pointE, pointF, pointG))

  "continuouslyNearingSegmentsStartingAt" should {

    "handle a starting segment that doesn't continuously near the reference point" in {
      continuouslyNearingSegmentsStartingAt(trajectory, segmentIndexCD, pointY, sfoCalculator) mustEqual 0
    }

    "handle a trajectory whose continuously nearing segments end before the trajectory does" in {
      continuouslyNearingSegmentsStartingAt(trajectory, segmentIndexAB, pointY, sfoCalculator) mustEqual 2
    }

    "handle a trajectory whose continuously nearing segments end when the trajectory does" in {
      continuouslyNearingSegmentsStartingAt(trajectory, segmentIndexDE, pointX, sfoCalculator) mustEqual 3
    }

    "throw on segmentIndex too low" in {
      continuouslyNearingSegmentsStartingAt(trajectory, -1, pointX, sfoCalculator) must throwA[IndexOutOfBoundsException]
    }

    "throw on segmentIndex too high" in {
      continuouslyNearingSegmentsStartingAt(trajectory, trajectory.segments.length, pointX, sfoCalculator) must throwA[IndexOutOfBoundsException]
    }
  }

  "continuouslyNearingSegmentsEndingAt" should {

    "handle an ending segment that doesn't continuously near the reference point" in {
      continuouslyNearingSegmentsEndingAt(trajectory, segmentIndexCD, pointY, sfoCalculator) mustEqual 0
    }

    "handle a trajectory whose continuously nearing segments start before the trajectory does" in {
      continuouslyNearingSegmentsEndingAt(trajectory, segmentIndexEF, pointX, sfoCalculator) mustEqual 3
    }

    "handle a trajectory whose continuously nearing segments start when the trajectory does" in {
      continuouslyNearingSegmentsEndingAt(trajectory, segmentIndexBC, pointY, sfoCalculator) mustEqual 2
    }

    "throw on segmentIndex too low" in {
      continuouslyNearingSegmentsEndingAt(trajectory, -1, pointX, sfoCalculator) must throwA[IndexOutOfBoundsException]
    }

    "throw on segmentIndex too high" in {
      continuouslyNearingSegmentsEndingAt(trajectory, trajectory.segments.length, pointX, sfoCalculator) must throwA[IndexOutOfBoundsException]
    }
  }

  "interpolateAtIntervals" should {

    "interpolate points on a trajectory whose segments cross differing numbers of rings: 0 rings (second segment), 1 ring (first and fourth segments), and more than 1 (third segment)" in {

      val referencePoint = LongLat(-122, 38)
      val pointR = LongLatAlt(-122, 40.7, 500) // 299.7 km; between 280 and 350 km
      val pointS = LongLatAlt(-121.9, 40.3, 400) // 255.4 km; between 210 and 280 km
      val pointT = LongLatAlt(-121.9, 40.1, 300) // 233.2 km; also between 210 and 280 km
      val pointU = LongLatAlt(-122.1, 39.2, 200) // 133.5 km; between 70 and 140 km (no points between 140 and 210 km)
      val pointV = LongLatAlt(-122.1, 38.5, 100) // 56.2 km; less than 70 km
      val sourcePositions = trajectoryFromPositions(Seq(pointR, pointS, pointT, pointU, pointV))

      val (sourceTrajectory, _) = ContinuouslyNearingTrajectory.newOption(sourcePositions, 0, referencePoint, sfoCalculator).get

      val targetTrajectory = TrajectoryUtils.interpolateAtIntervals(sourceTrajectory, 70000)
      val targetPositions = targetTrajectory.positions

      targetPositions.size mustEqual 4

      targetPositions(70000).angle.asCompassDegrees must beCloseTo(352.235400 within significantFigures) // ~(-122.100010, 38.625875)
      targetPositions(70000).altitudeInMeters must beCloseTo(117.981271 within significantFigures)

      targetPositions(140000).angle.asCompassDegrees must beCloseTo(356.305703 within significantFigures) // ~(-122.086899, 39.259719)
      targetPositions(140000).altitudeInMeters must beCloseTo(206.633631 within significantFigures)

      targetPositions(210000).angle.asCompassDegrees must beCloseTo(0.613227 within significantFigures) // ~(-121.946771, 39.891761)
      targetPositions(210000).altitudeInMeters must beCloseTo(276.85694 within significantFigures)

      targetPositions(280000).angle.asCompassDegrees must beCloseTo(0.138516 within significantFigures) // ~(-121.955503, 40.522587)
      targetPositions(280000).altitudeInMeters must beCloseTo(455.643761 within significantFigures)
    }

    "interpolate at a distance that floating-point noise puts just past the trajectory's end" in {
      // Each trajectory ends exactly 1,000 m from the reference point, so 1,000 m is a distance to interpolate at. But
      // floating-point noise puts the point at 1,000 m just past the end of the last segment (a relative position of
      // 1.0000000000000002). A search found these coordinates; their last digits matter. There are three in case a
      // different JVM's floating-point results avoid the noise for one of them.
      val referencePoint = sfoData.thresholdCenter10R
      val trajectories = Seq(
        Seq(LongLatAlt(-122.39140805906345, 37.640648821692170, 150), LongLatAlt(-122.39303214498864, 37.635304070596740, 100)),
        Seq(LongLatAlt(-122.38393679123085, 37.638732832074155, 150), LongLatAlt(-122.39303214498865, 37.635304070596740, 100)),
        Seq(LongLatAlt(-122.40066304408057, 37.639399913307706, 150), LongLatAlt(-122.39303214498864, 37.635304070596740, 100))
      ).map { positions =>
        ContinuouslyNearingTrajectory.newOption(trajectoryFromPositions(positions), 0, referencePoint, sfoCalculator).get._1
      }

      trajectories.map(TrajectoryUtils.interpolateAtIntervals(_, 1000).positions.get(1000).map(_.altitudeInMeters)) must contain(beSome(beCloseTo(100.0 within significantFigures))).foreach
    }

    "interpolate at a distance that floating-point noise puts just past one segment's end and just before the next's start" in {
      // Each trajectory's middle point is exactly 1,000 m from the reference point, so 1,000 m is a distance to
      // interpolate at. But floating-point noise puts the point at 1,000 m just past the end of the first segment (a
      // relative position like 1.0000000000000002) and just before the start of the second (like -2.6E-16). A search
      // found these coordinates; their last digits matter. There are three in case a different JVM's floating-point
      // results avoid the noise for one of them.
      val referencePoint = sfoData.thresholdCenter10R
      val trajectories = Seq(
        Seq(LongLatAlt(-122.38269868175385, 37.63653549531613, 150), LongLatAlt(-122.39303214498865, 37.63530407059674, 100), LongLatAlt(-122.39233854441848, 37.63142049872130, 50)),
        Seq(LongLatAlt(-122.40206047602176, 37.63845709795564, 150), LongLatAlt(-122.39303214498865, 37.63530407059674, 100), LongLatAlt(-122.39575718902867, 37.63366983984756, 50)),
        Seq(LongLatAlt(-122.38649260206981, 37.639596291498336, 150), LongLatAlt(-122.39303214498865, 37.63530407059674, 100), LongLatAlt(-122.39415812724565, 37.63145272654952, 50))
      ).map { positions =>
        ContinuouslyNearingTrajectory.newOption(trajectoryFromPositions(positions), 0, referencePoint, sfoCalculator).get._1
      }

      trajectories.map(TrajectoryUtils.interpolateAtIntervals(_, 1000).positions.get(1000).map(_.altitudeInMeters)) must contain(beSome(beCloseTo(100.0 within significantFigures))).foreach
    }
  }
}
