package com.dmanchester.approachminder

import com.typesafe.scalalogging.StrictLogging

import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Paths}

object PipelineMain extends StrictLogging {

  def main(args: Array[String]): Unit = {

    val params = Pipeline.RunParams(
      inputDir = "/home/dan/flight-tracking/opensky-data-as-of--2013-01-12--0029/",
      filesForModels = "all--2022-11-*.json",
      filesForTesting = "all--2022-12-06T*.json"
    )
    val outputFile = "/tmp/trajectoriesWithBestFits.json"

    val trajectoriesWithBestFitsJson = Pipeline.run(params)
    Files.write(Paths.get(outputFile), trajectoriesWithBestFitsJson.getBytes(StandardCharsets.UTF_8))
    logger.info("Output file written!")
  }
}
