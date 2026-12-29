package com.dmanchester.approachminder

import com.dmanchester.approachminder.airports.RunwayAndReferencePoint
import com.dmanchester.approachminder.io.Output.openSkyTrajectoriesToJson
import com.dmanchester.approachminder.io.TrajectoryExtraction
import com.dmanchester.approachminder.modeling.{ApproachModeling, ApproachesAndLandingsExtraction, TrajectoryTesting}
import com.dmanchester.approachminder.testsupport.data.Airports.{oak, sfo}
import com.typesafe.scalalogging.StrictLogging

/**
 * The analysis pipeline, end to end: OpenSky files go in, and JSON of the tested trajectories, with each position's
 * best model fit, comes out.
 */
object Pipeline extends StrictLogging {

  /**
   * The parameters of a run of the pipeline.
   *
   * @param inputDir The directory containing the OpenSky files.
   * @param filesForModels A glob for the files whose trajectories train the approach models.
   * @param filesForTesting A glob for the files whose trajectories are tested against the models.
   */
  case class RunParams(
    inputDir: String,
    filesForModels: String,
    filesForTesting: String,
    timeGapSecsForPartitioning: Int = 300,
    approachModelIntervalLengthInMeters: Int = 100,
    maxThresholdDistanceInMeters: Int = Int.MaxValue,  // No limit, as when the visualization's data.json was first generated
    maxNormalizedEuclideanDistance: Double = 5.0
  )

  /**
   * Run the pipeline.
   *
   * @return The JSON, in the format of the visualization's data.json.
   */
  def run(params: RunParams): String = {

    val trajectoriesForModelsUnfiltered = TrajectoryExtraction.openSkyFilesToTrajectories(params.inputDir, params.filesForModels, params.timeGapSecsForPartitioning)
    val trajectoriesForModels = trajectoriesForModelsUnfiltered.filter(_.isPossiblyFixedWingPowered)
    logger.info(s"${trajectoriesForModels.length} trajectories for models (after filtering)")

    val runwaysAndReferencePoints = (sfo.runways :++ oak.runways).map { runway =>
      RunwayAndReferencePoint(runway, runway.opposite.thresholdCenter)
    }

    val approachesAndLandings = trajectoriesForModels.flatMap { trajectory =>
      ApproachesAndLandingsExtraction.extract(trajectory, runwaysAndReferencePoints)
    }

    logger.info(s"${approachesAndLandings.length} approaches and landings")

    val approachModelsUnsorted = ApproachModeling.constructModels(approachesAndLandings, params.approachModelIntervalLengthInMeters)
    val approachModels = approachModelsUnsorted.toSeq.sortBy(model => (model.runway.airport.icaoID, model.runway.name)) // Apply a sort to ensure consistent behavior.
    logger.info(s"${approachModels.size} approach models")

    val trajectoriesForTestingUnfiltered = TrajectoryExtraction.openSkyFilesToTrajectories(params.inputDir, params.filesForTesting, params.timeGapSecsForPartitioning)
    val trajectoriesForTesting = trajectoriesForTestingUnfiltered.filter(_.isPossiblyFixedWingPowered)
    logger.info(s"${trajectoriesForTesting.length} trajectories for testing (after filtering)")

    val trajectoriesWithBestFits = trajectoriesForTesting.map { trajectory =>
      TrajectoryTesting.testForBestFits(approachModels, trajectory, params.maxThresholdDistanceInMeters, params.maxNormalizedEuclideanDistance)
    }
    logger.info("Trajectories tested")

    openSkyTrajectoriesToJson(trajectoriesWithBestFits)
  }
}
