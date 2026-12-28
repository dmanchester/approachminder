package com.dmanchester.approachminder.mainmethods

import com.dmanchester.approachminder.airports.RunwayAndReferencePoint
import com.dmanchester.approachminder.data.Airports.{oak, sfo}
import com.dmanchester.approachminder.io.Output.openSkyTrajectoriesToJson
import com.dmanchester.approachminder.io.TrajectoryExtraction
import com.dmanchester.approachminder.modeling.{ApproachModeling, ApproachesAndLandingsExtraction, TrajectoryTesting}
import com.typesafe.scalalogging.StrictLogging

import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Paths}

object Main extends StrictLogging {

  def main(args: Array[String]): Unit = {

    val inputDir = "/home/dan/flight-tracking/opensky-data-as-of--2013-01-12--0029/"
    val filesForModels = "all--2022-11-*.json"
    val filesForTesting = "all--2022-12-06T*.json"
    val timeGapSecsForPartitioning = 300
    val approachModelIntervalLengthInMeters = 100
    val maxThresholdDistanceInMeters = Int.MaxValue  // No limit, as when the visualization's data.json was first generated
    val maxNormalizedEuclideanDistance = 5.0
    val outputFile = "/tmp/trajectoriesWithBestFits.json"

    val trajectoriesForModelsUnfiltered = TrajectoryExtraction.openSkyFilesToTrajectories(inputDir, filesForModels, timeGapSecsForPartitioning)
    val trajectoriesForModels = trajectoriesForModelsUnfiltered.filter(_.isPossiblyFixedWingPowered)
    logger.info(s"${trajectoriesForModels.length} trajectories for models (after filtering)")

    val runwaysAndReferencePoints = (sfo.runways :++ oak.runways).map { runway =>
      RunwayAndReferencePoint(runway, runway.opposite.thresholdCenter)
    }

    val approachesAndLandings = trajectoriesForModels.flatMap { trajectory =>
      ApproachesAndLandingsExtraction.extract(trajectory, runwaysAndReferencePoints)
    }

    logger.info(s"${approachesAndLandings.length} approaches and landings")

    val approachModelsUnsorted = ApproachModeling.constructModels(approachesAndLandings, approachModelIntervalLengthInMeters)
    val approachModels = approachModelsUnsorted.toSeq.sortBy(model => (model.runway.airport.icaoID, model.runway.name)) // Apply a sort to ensure consistent behavior.
    logger.info(s"${approachModels.size} approach models")

    val trajectoriesForTestingUnfiltered = TrajectoryExtraction.openSkyFilesToTrajectories(inputDir, filesForTesting, timeGapSecsForPartitioning)
    val trajectoriesForTesting = trajectoriesForTestingUnfiltered.filter(_.isPossiblyFixedWingPowered)
    logger.info(s"${trajectoriesForTesting.length} trajectories for testing (after filtering)")

    val trajectoriesWithBestFits = trajectoriesForTesting.map { trajectory =>
      TrajectoryTesting.testForBestFits(approachModels, trajectory, maxThresholdDistanceInMeters, maxNormalizedEuclideanDistance)
    }
    logger.info("Trajectories tested")

    val trajectoriesWithBestFitsJson = openSkyTrajectoriesToJson(trajectoriesWithBestFits)
    Files.write(Paths.get(outputFile), trajectoriesWithBestFitsJson.getBytes(StandardCharsets.UTF_8))
    logger.info("Output file written!")
  }
}
