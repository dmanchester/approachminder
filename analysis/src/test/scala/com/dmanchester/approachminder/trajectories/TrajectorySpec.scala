package com.dmanchester.approachminder.trajectories

import com.dmanchester.approachminder.positionreports.*
import com.dmanchester.approachminder.testsupport.TestHelpers.trajectoryFromPositions
import org.specs2.mutable.*

class TrajectorySpec extends Specification {

  private val trajectory = trajectoryFromPositions(Seq(6, 11, 4, 12, 3, 13))  // Fun fact: a Trajectory can contain non-longitude/latitude data
  private val predicateGreaterThan10: Int => Boolean = { _ > 10 }

  "isPossiblyFixedWingPowered" should {

    def trajectoryWithCategory(category: Option[AircraftCategory]) = Trajectory.newOption(Seq(1, 2), "(icao24)", None, category).get

    "be true when the category is unknown" in {
      trajectoryWithCategory(None).isPossiblyFixedWingPowered must beTrue
    }

    "be true when the category is blank" in {
      trajectoryWithCategory(Some(NoInfoAtAll)).isPossiblyFixedWingPowered must beTrue
      trajectoryWithCategory(Some(NoADSBEmitterCategoryInfo)).isPossiblyFixedWingPowered must beTrue
    }

    "be true for the fixed-wing powered categories" in {
      val categories = Seq(Light, Small, Large, HighVortexLarge, Heavy, HighPerformance, UnmannedAerialVehicle)
      categories.filterNot(category => trajectoryWithCategory(Some(category)).isPossiblyFixedWingPowered) must empty
    }

    "be false for all other categories" in {
      val categories = Seq(Rotorcraft, GliderOrSailplane, LighterThanAir, ParachutistOrSkydiver, UltralightOrHanggliderOrParaglider,
        Reserved, SpaceOrTransatmosphericVehicle, SurfaceVehicleEmergencyVehicle, SurfaceVehicleServiceVehicle, PointObstacle,
        ClusterObstacle, LineObstacle)
      categories.filter(category => trajectoryWithCategory(Some(category)).isPossiblyFixedWingPowered) must empty
    }
  }

  "drop" should {

    "return the same trajectory when dropping no positions" in {
      trajectory.drop(0) must beSome(trajectory)
    }

    "drop positions from the start, keeping the trajectory's identifiers" in {
      val identifiedTrajectory = Trajectory.newOption(Seq(6, 11, 4, 12), "abcd12", Some("LAU802"), Some(Large)).get
      identifiedTrajectory.drop(1) must beSome(Trajectory.newOption(Seq(11, 4, 12), "abcd12", Some("LAU802"), Some(Large)).get)
    }

    "return a trajectory when exactly two positions remain" in {
      trajectory.drop(trajectory.positions.length - 2) must beSome(trajectoryFromPositions(Seq(3, 13)))
    }

    "return None when fewer than two positions remain" in {
      trajectory.drop(trajectory.positions.length - 1) must beNone
      trajectory.drop(trajectory.positions.length) must beNone
      trajectory.drop(trajectory.positions.length + 1) must beNone
    }
  }

  "truncateWhere" should {

    "truncate if a position matching the predicate is found" in {
      val truncatedTrajectory = trajectory.truncateWhere(1, predicateGreaterThan10)
      truncatedTrajectory mustEqual trajectoryFromPositions(Seq(6, 11, 4))
    }

    "do nothing if a position matching the predicate isn't found" in {
      val predicate: Int => Boolean = { _ > 20 }
      val truncatedTrajectory = trajectory.truncateWhere(1, predicate)
      truncatedTrajectory mustEqual trajectory
    }

    "do nothing if the last position is specified" in {
      val truncatedTrajectory = trajectory.truncateWhere(trajectory.positions.length - 1, predicateGreaterThan10)
      truncatedTrajectory mustEqual trajectory
    }

    "throw on positionIndex too low" in {
      trajectory.truncateWhere(0, predicateGreaterThan10) must throwA[IndexOutOfBoundsException]
    }

    "throw on positionIndex too high" in {
      trajectory.truncateWhere(trajectory.positions.length, predicateGreaterThan10) must throwA[IndexOutOfBoundsException]
    }
  }
}