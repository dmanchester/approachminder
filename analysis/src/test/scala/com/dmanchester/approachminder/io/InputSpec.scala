package com.dmanchester.approachminder.io

import com.dmanchester.approachminder.io.Input.{SingleOpenSkyFileToVectorsFailure, SingleOpenSkyFileToVectorsSuccess}
import com.dmanchester.approachminder.positionreports.{AircraftCategory, OpenSkyVector, PositionSource}
import org.specs2.mutable.*

import java.nio.file.{Path, Paths}

class InputSpec extends Specification {

  private val vectorLAU802 = OpenSkyVector(
    "abcd12",
    Some("LAU802"),
    "United States",
    Some(1668315955),
    1668315955,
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
    PositionSource.byId(0),
    AircraftCategory.byId(1)
  )

  private val vectorLAU1212 = OpenSkyVector(
    "cdef34",
    Some("LAU1212"),
    "Germany",
    Some(1668315955),
    1668315955,
    Some(-122.729),
    Some(38.0925),
    Some(5105.4),
    false,
    Some(217.63),
    Some(166.88),
    Some(-10.4),
    Some(5120.64),
    None,
    false,
    PositionSource.byId(0),
    AircraftCategory.byId(0)
  )

  private val pathEmptyJson = getResourcePath("empty.json")
  private val pathTwoVectors = getResourcePath("two-vectors.json")
  private val pathNotJson = getResourcePath("not-json.txt")
  private val pathOneVectorTwoNonJsonLines = getResourcePath("one-vector--two-non-json-lines.json")
  private val pathOneGoodVectorOneBad = getResourcePath("one-good-vector--one-bad-vector.json")
  private val pathBlankCallsignMidFlight = getResourcePath("one-aircraft--blank-callsign-mid-flight.json")

  "parseCallsign" should {

    "strip a callsign's trailing whitespace" in {
      Input.parseCallsign(Some("LAU802  ")) must beSome("LAU802")
    }

    "read an all-whitespace callsign as no callsign" in {
      Input.parseCallsign(Some("        ")) must beNone
    }

    "read an empty callsign as no callsign" in {
      Input.parseCallsign(Some("")) must beNone
    }

    "read a null callsign as no callsign" in {
      Input.parseCallsign(None) must beNone
    }
  }

  "singleOpenSkyFileToVectors" should {

    "handle an empty input file" in {
      val result = Input.singleOpenSkyFileToVectors(pathEmptyJson)
      result mustEqual SingleOpenSkyFileToVectorsSuccess(Seq.empty)
    }

    "process a typical file correctly" in {
      val result = Input.singleOpenSkyFileToVectors(pathTwoVectors)
      result mustEqual SingleOpenSkyFileToVectorsSuccess(Seq(
        vectorLAU802,
        vectorLAU1212
      ))
    }

    "handle a file that isn't JSON" in {
      val result = Input.singleOpenSkyFileToVectors(pathNotJson)
      result must beLike {
        case SingleOpenSkyFileToVectorsFailure(message) =>
          message must startWith("Unrecognized token 'This'")
      }
    }

    "handle a file with mixed JSON/non-JSON content (OK to reject whole file)" in {
      val result = Input.singleOpenSkyFileToVectors(pathOneVectorTwoNonJsonLines)
      result must beLike {
        case SingleOpenSkyFileToVectorsFailure(message) =>
          message must startWith("Unrecognized token 'That'")
      }
    }

    "handle a file with bad vectors (OK to reject whole file)" in {
      val result = Input.singleOpenSkyFileToVectors(pathOneGoodVectorOneBad)
      result must beLike {
        case SingleOpenSkyFileToVectorsFailure(message) =>
          message must contain("error.expected.jsstring")
      }
    }

    "read an all-whitespace callsign as no callsign" in {
      val result = Input.singleOpenSkyFileToVectors(pathBlankCallsignMidFlight)
      result must beLike {
        case SingleOpenSkyFileToVectorsSuccess(vectors) =>
          vectors.map(_.callsign) mustEqual Seq(Some("LAU802"), Some("LAU802"), None, Some("LAU802"), Some("LAU802"))
      }
    }
  }

  "openSkyFilesToVectors" should {
    "handle a mix of good and bad files" in {

      val paths = Seq(
        pathEmptyJson,  // will succeed
        pathTwoVectors,  // will succeed
        pathNotJson,  // will fail
        pathOneVectorTwoNonJsonLines,  // will fail
        pathTwoVectors,  // will succeed
        pathEmptyJson,  // will succeed
        pathOneGoodVectorOneBad  // will fail
      )
      val result = Input.openSkyFilesToVectors(paths)

      result.totalFiles mustEqual 7
      result.successFiles mustEqual 4
      result.failedFiles mustEqual 3

      result.vectors mustEqual Seq(
        vectorLAU802,
        vectorLAU1212,
        vectorLAU802,
        vectorLAU1212
      )

      result.errors.length mustEqual 3
      // Spot-check the middle error
      result.errors(1).file mustEqual pathOneVectorTwoNonJsonLines
      result.errors(1).message must startWith("Unrecognized token 'That'")
    }
  }

  private def getResourcePath(filename: String): Path = Paths.get(getClass.getResource(s"/io/$filename").toURI)
}