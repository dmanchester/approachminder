package com.dmanchester.approachminder.io

import com.dmanchester.approachminder.io.TrajectoryExtraction.{openSkyFilesToTrajectories, partitionByICAO24, positionReportsToTrajectories, resolveTimeConflicts}
import com.dmanchester.approachminder.positionreports.{AircraftCategory, HasICAO24, Heavy, Large, NoInfoAtAll}
import com.dmanchester.approachminder.testsupport.types.{ICAO24WithSomeText, PositionReportIdentifiersWithSomeText, TimeWithSomeText}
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

  "resolveTimeConflicts" should {

    "handle an empty Seq" in {
      resolveTimeConflicts(Seq.empty[TimeWithSomeText]) must empty
    }

    "handle a single element" in {
      val elements = Seq(TimeWithSomeText(10, "a"))
      resolveTimeConflicts(elements) mustEqual elements
    }

    "leave elements unchanged when no times conflict" in {
      val elements = Seq(TimeWithSomeText(10, "a"), TimeWithSomeText(20, "b"), TimeWithSomeText(30, "c"))
      resolveTimeConflicts(elements) mustEqual elements
    }

    "keep only the last of the elements that share a time, wherever they fall in the sequence" in {
      val elements = Seq(
        TimeWithSomeText(10, "first"),
        TimeWithSomeText(10, "second"),
        TimeWithSomeText(20, "only"),
        TimeWithSomeText(30, "first"),
        TimeWithSomeText(30, "second"),
        TimeWithSomeText(30, "third"),
        TimeWithSomeText(40, "first"),
        TimeWithSomeText(40, "second")
      )

      resolveTimeConflicts(elements) mustEqual Seq(
        TimeWithSomeText(10, "second"),
        TimeWithSomeText(20, "only"),
        TimeWithSomeText(30, "third"),
        TimeWithSomeText(40, "second")
      )
    }
  }

  "positionReportsToTrajectories" should {

    val timeGapSecs = 300

    def report(icao24: String, timePosition: Int, text: String, category: AircraftCategory = Large, callsign: Option[String] = Some("CALL1")) =
      PositionReportIdentifiersWithSomeText(icao24, callsign, timePosition, category, text)

    "handle an empty Seq" in {
      positionReportsToTrajectories(Seq.empty[PositionReportIdentifiersWithSomeText], timeGapSecs) must empty
    }

    "create a trajectory per aircraft from interleaved reports, ordering trajectories by when an aircraft first appears and sorting each one's positions by time" in {
      val reports = Seq(
        report("ONE", 20, "one-b"),
        report("TWO", 15, "two-b"),
        report("ONE", 10, "one-a"),
        report("TWO", 5, "two-a"),
        report("ONE", 30, "one-c")
      )

      val trajectories = positionReportsToTrajectories(reports, timeGapSecs)

      trajectories.map(_.icao24) mustEqual Seq("ONE", "TWO")
      trajectories(0).positions.map(_.text) mustEqual Seq("one-a", "one-b", "one-c")
      trajectories(1).positions.map(_.text) mustEqual Seq("two-a", "two-b")
    }

    "resolve a time conflict in favor of the report that comes later in the input, even after sorting" in {
      val reports = Seq(
        report("ONE", 20, "earlier"),
        report("ONE", 10, "only"),
        report("ONE", 20, "later")
      )

      val trajectories = positionReportsToTrajectories(reports, timeGapSecs)

      trajectories.length mustEqual 1
      trajectories.head.positions.map(_.text) mustEqual Seq("only", "later")
    }

    "split an aircraft's reports on a time gap, assigning each trajectory its callsign but the category that is most common across all of the aircraft's reports" in {
      val reports = Seq(
        report("ONE", 0, "a", Large, Some("CALL1")),
        report("ONE", 10, "b", Large, Some("CALL1")),
        report("ONE", 20, "c", Large, Some("CALL1")),
        // A gap of timeGapSecs splits the reports. Taken alone, the second trajectory's reports would make it Heavy.
        report("ONE", 20 + timeGapSecs, "d", Heavy, Some("CALL2")),
        report("ONE", 30 + timeGapSecs, "e", Heavy, Some("CALL2"))
      )

      val trajectories = positionReportsToTrajectories(reports, timeGapSecs)

      trajectories.length mustEqual 2
      trajectories.map(_.positions.map(_.text)) mustEqual Seq(Seq("a", "b", "c"), Seq("d", "e"))
      trajectories.map(_.callsign) mustEqual Seq(Some("CALL1"), Some("CALL2"))
      trajectories.map(_.category) mustEqual Seq(Some(Large), Some(Large))
    }

    "assign no category when all of an aircraft's reports have blank categories" in {
      val reports = Seq(
        report("ONE", 0, "a", NoInfoAtAll),
        report("ONE", 10, "b", NoInfoAtAll)
      )

      positionReportsToTrajectories(reports, timeGapSecs).map(_.category) mustEqual Seq(None)
    }

    "drop partitions with only one report: an aircraft with a single report, and a report isolated by time gaps" in {
      val reports = Seq(
        report("ONE", 0, "lone"),
        report("TWO", 0, "a"),
        report("TWO", 10, "b"),
        report("TWO", 10 + timeGapSecs, "isolated"),
        report("TWO", 10 + 2 * timeGapSecs, "c"),
        report("TWO", 20 + 2 * timeGapSecs, "d")
      )

      val trajectories = positionReportsToTrajectories(reports, timeGapSecs)

      trajectories.map(_.icao24) mustEqual Seq("TWO", "TWO")
      trajectories.map(_.positions.map(_.text)) mustEqual Seq(Seq("a", "b"), Seq("c", "d"))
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

    "resolve a time conflict between files in favor of the file that comes later alphabetically" in {
      val resourceDir = Paths.get(getClass.getResource("/io").toURI).toString
      val trajectories = openSkyFilesToTrajectories(resourceDir, "one-aircraft--time-conflict-across-files--*.json", 300)

      trajectories.length mustEqual 1
      val positions = trajectories.head.positions
      positions.map(_.timePosition) mustEqual Seq[BigInt](1668315955, 1668315960, 1668315965, 1668315970)

      // Both files have a report at 1668315965. The second file's has a later lastContact and its own position.
      positions(2).lastContact mustEqual BigInt(1668315966)
      positions(2).longitude mustEqual -122.2592
      positions(2).altitudeMeters mustEqual 1751.6
    }
  }
}
