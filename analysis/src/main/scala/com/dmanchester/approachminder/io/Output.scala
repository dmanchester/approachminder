package com.dmanchester.approachminder.io

import com.dmanchester.approachminder.modeling.ModelFitWithDisplayFields
import com.dmanchester.approachminder.positionreports.OpenSkyPositionReport
import com.dmanchester.approachminder.trajectories.Trajectory
import play.api.libs.json.*

import java.time.Instant
import java.time.format.DateTimeFormatter
import scala.math.BigDecimal.RoundingMode

object Output {

  private def scaled(value: BigDecimal, scale: Int): BigDecimal = value.setScale(scale, RoundingMode.HALF_EVEN)

  private def scaled(value: Double, scale: Int): BigDecimal = scaled(BigDecimal.valueOf(value), scale)

  private def positionToJsObject(position: OpenSkyPositionReport): JsObject = {

    val instant = Instant.ofEpochSecond(position.timePosition.toLong)

    Json.obj(
      "time" -> DateTimeFormatter.ISO_INSTANT.format(instant),
      "longitude" -> position.longitude,
      "latitude" -> position.latitude,
      "altitude" -> scaled(position.altitudeMeters, 0),
      "onGround" -> position.onGround,
      "velocity" -> position.velocity.map(scaled(_, 0)),
      "trueTrack" -> position.trueTrack.map(scaled(_, 0)),
      "verticalRate" -> position.verticalRate.map(scaled(_, 1)),
      "squawk" -> position.squawk
    )
  }

  private def modelFitToJsObject(modelFitWithDisplayFields: ModelFitWithDisplayFields) = Json.obj(
    "airport" -> modelFitWithDisplayFields.modelFit.model.runway.airport.icaoID,
    "runway" -> modelFitWithDisplayFields.modelFit.model.runway.name,
    "thresholdDistance" -> scaled(modelFitWithDisplayFields.thresholdDistanceInMeters, 0),
    "verticalDeviation" -> scaled(modelFitWithDisplayFields.modelFit.deviation.altitudeDevInMeters, 0),
    "horizontalDeviation" -> scaled(modelFitWithDisplayFields.horizontalDevInMeters, 0),
    "stdDevs" -> scaled(modelFitWithDisplayFields.modelFit.deviation.normalizedEuclideanDistance, 1)
  )

  private val positionWithModelFitWrites = new Writes[(OpenSkyPositionReport, Option[ModelFitWithDisplayFields])] {

    override def writes(positionWithModelFit: (OpenSkyPositionReport, Option[ModelFitWithDisplayFields])): JsValue = {
      positionToJsObject(positionWithModelFit._1) + (
        "modelFit" -> positionWithModelFit._2.map(modelFitToJsObject).getOrElse(JsNull)
      )
    }
  }

  private val positionsWithModelFitsWrites: Writes[Seq[(OpenSkyPositionReport, Option[ModelFitWithDisplayFields])]] =
    Writes.seq(positionWithModelFitWrites)

  private val trajectoryWithModelFitsWrites = new Writes[Trajectory[(OpenSkyPositionReport, Option[ModelFitWithDisplayFields])]] {

    override def writes(trajectoryWithModelFits: Trajectory[(OpenSkyPositionReport, Option[ModelFitWithDisplayFields])]): JsValue = {

      Json.obj(
        "icao24" -> trajectoryWithModelFits.icao24,
        "callsign" -> trajectoryWithModelFits.callsign,
        "category" -> trajectoryWithModelFits.category.map(_.getClass.getSimpleName),  // TODO Switch to a category descriptor that's more user-friendly (but still shorter than the descriptions; e.g., "Large (75000 to 300000 lbs)")
        "positions" -> positionsWithModelFitsWrites.writes(trajectoryWithModelFits.positions)
      )
    }
  }

  private val trajectoriesWithModelFitsWrites: Writes[Seq[Trajectory[(OpenSkyPositionReport, Option[ModelFitWithDisplayFields])]]] = Writes.seq(trajectoryWithModelFitsWrites)

  /**
   * Produce JSON for a sequence of trajectories. The trajectories' positions are expected to be a 2-tuple with an
   * OpenSkyPositionReport as the first element.
   *
   * As the second element, each position's tuple can optionally have a ModelFitWithDisplayFields. (This element would
   * represent the best fit from having tested the position against a series of models.)
   *
   * @param trajectories The trajectories.
   * @return The JSON.
   */
  def openSkyTrajectoriesToJson(trajectories: Seq[Trajectory[(OpenSkyPositionReport, Option[ModelFitWithDisplayFields])]]): String = {
    val trajectoriesJson = Json.toJson(trajectories)(trajectoriesWithModelFitsWrites)
    trajectoriesJson.toString()
  }
}
