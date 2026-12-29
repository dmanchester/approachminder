package com.dmanchester.approachminder.io

import com.dmanchester.approachminder.io.TrajectoryExtraction.{openSkyFilesToTrajectories, partitionByICAO24}
import com.dmanchester.approachminder.positionreports.HasICAO24
import com.dmanchester.approachminder.testsupport.types.ICAO24WithSomeText
import org.specs2.mutable.*

import java.nio.file.Paths

class TrajectoryExtractionSpec extends Specification {

  "partitionByICAO24" should {

    "handle an empty Seq" in {
      val elements = Seq.empty[HasICAO24]
      val partitionedElements = partitionByICAO24(elements)
      partitionedElements must empty
    }

    // Spell out numbers to ensure a 1-2-3/one-two-three ordering didn't result from an explicit sort.
    val aircraftOneElementOne = ICAO24WithSomeText("ONE", "one")
    val aircraftOneElementTwo = ICAO24WithSomeText("ONE", "two")
    val aircraftOneElementThree = ICAO24WithSomeText("ONE", "three")
    val aircraftTwoElementOne = ICAO24WithSomeText("TWO", "one")
    val aircraftTwoElementTwo = ICAO24WithSomeText("TWO", "two")
    val aircraftTwoElementThree = ICAO24WithSomeText("TWO", "three")
    val aircraftTwoElementFour = ICAO24WithSomeText("TWO", "four")
    val aircraftThreeElementOne = ICAO24WithSomeText("THREE", "one")
    val aircraftThreeElementTwo = ICAO24WithSomeText("THREE", "two")

    "group elements by ICAO value, with each group's elements retaining their ordering; and with the groups themselves ordered by when an ICAO24 value first appeared in the input data" in {
      val elements = Seq(
        aircraftOneElementOne,
        aircraftTwoElementOne,
        aircraftTwoElementTwo,
        aircraftOneElementTwo,
        aircraftThreeElementOne,
        aircraftOneElementThree,
        aircraftTwoElementThree,
        aircraftTwoElementFour,
        aircraftThreeElementTwo
      )

      val partitionedElements = partitionByICAO24(elements)

      partitionedElements.length mustEqual 3

      partitionedElements(0).mustEqual(("ONE", Seq(
        aircraftOneElementOne,
        aircraftOneElementTwo,
        aircraftOneElementThree
      )))

      partitionedElements(1).mustEqual(("TWO", Seq(
        aircraftTwoElementOne,
        aircraftTwoElementTwo,
        aircraftTwoElementThree,
        aircraftTwoElementFour
      )))

      partitionedElements(2).mustEqual(("THREE", Seq(
        aircraftThreeElementOne,
        aircraftThreeElementTwo
      )))
    }
  }

  "openSkyFilesToTrajectories" should {

    "not split a trajectory on a report with an all-whitespace callsign" in {
      val resourceDir = Paths.get(getClass.getResource("/io").toURI).toString
      val trajectories = openSkyFilesToTrajectories(resourceDir, "one-aircraft--blank-callsign-mid-flight.json", 300)

      trajectories.length mustEqual 1
      trajectories.head.callsign must beSome("LAU802")
      trajectories.head.positions.length mustEqual 5
    }
  }
}
