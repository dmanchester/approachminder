package com.dmanchester.approachminder

import org.specs2.matcher.ContentMatchers
import org.specs2.mutable.*
import play.api.libs.json.{JsArray, JsObject, Json}

import java.nio.file.{Files, Paths, StandardCopyOption}

/**
 * An end-to-end test of the pipeline: a golden-file, or snapshot, test. It runs the pipeline on a sample of OpenSky
 * data and compares the output with the expected output in a file.
 *
 * The sample: models are trained on two days of November 2022 data, chosen for their many landings, and tested on the
 * eight minutes of December 6 around the window the visualization shows. Each input file merges the OpenSky API's
 * responses for one day.
 *
 * When the output changes intentionally, accept the change by rerunning the test with the environment variable
 * PIPELINE_SPEC__UPDATE_EXPECTED_OUTPUT_FILE=true, which rewrites the expected-output file. Review its diff before
 * committing.
 *
 * Paths are relative to the analysis directory, the working directory of both sbt and IntelliJ.
 */
class PipelineSpec extends Specification with ContentMatchers {

  private val inputDir = Paths.get("src/test/resources/pipeline")
  private val expectedOutputFile = inputDir.resolve("expected-output.json")
  private val actualOutputFile = Paths.get("target/pipeline-actual-output.json")

  private val updateExpectedOutputFile = sys.env.get("PIPELINE_SPEC__UPDATE_EXPECTED_OUTPUT_FILE").contains("true")

  "Pipeline.run" should {

    "produce the expected output from the sample input" in {

      Files.isDirectory(inputDir) must beTrue.setMessage(s"No input directory at $inputDir; run the test from the analysis directory")

      val params = Pipeline.RunParams(
        inputDir = inputDir.toString,
        filesForModels = "input--models--*.json",
        filesForTesting = "input--testing--*.json"
      )
      Files.createDirectories(actualOutputFile.getParent)
      Files.writeString(actualOutputFile, toGoldenFormat(Pipeline.run(params)))

      if (updateExpectedOutputFile) {
        Files.copy(actualOutputFile, expectedOutputFile, StandardCopyOption.REPLACE_EXISTING)
        skipped(s"Updated $expectedOutputFile. Review its diff before committing.")
      } else {
        (actualOutputFile.toFile must haveSameLinesAs(expectedOutputFile.toFile)).toResult
      }
    }
  }

  /**
   * Reformat the pipeline's JSON so that a diff shows which trajectories and positions changed: each trajectory's
   * fields other than its positions go on one line, and each position goes on a line of its own. The result is still
   * JSON, with the same content.
   */
  private def toGoldenFormat(json: String): String = {

    val trajectories = Json.parse(json).as[JsArray].value

    val trajectoryBlocks = trajectories.map { trajectory =>
      val trajectoryObject = trajectory.as[JsObject]
      // The positions come last in each trajectory. Drop the other fields' closing brace, so the positions can follow.
      val otherFields = Json.stringify(trajectoryObject - "positions").dropRight(1)
      val positions = (trajectoryObject \ "positions").as[JsArray].value.map(position => "    " + Json.stringify(position))
      s"  $otherFields,\"positions\":[\n${positions.mkString(",\n")}\n  ]}"
    }

    trajectoryBlocks.mkString("[\n", ",\n", "\n]\n")
  }
}
