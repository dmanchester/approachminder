package com.dmanchester.approachminder

import com.dmanchester.approachminder.experimental.{AIXM, AIXMRepository}
import _root_.io.dylemma.spac.xml.JavaxSource

object ThrowawayAIXMParse {

  def main(args: Array[String]): Unit = {

    val (airportHeliports, runways, runwayDirections) = AIXM.parseAptXml("/home/dan/APT_AIXM.xml")
//    val (airportHeliports, runways, runwayDirections) = AIXM.parseAptXml(JavaxSource.fromInputStream { getClass.getResourceAsStream("/experimental/APT_AIXM_snippet.xml") })

//    println(s"${airportHeliports.length} airports, ${runways.length} runways, ${runwayDirections.length} runway directions")
////    println(Seq(airportHeliports, runways, runwayDirections).mkString("\n"))
////    println(s"10 airports/heliports:\n${airportHeliports.slice(1000, 1009).mkString("\n")}")
//    val firstRunwayDirectionWithoutRunwayEnd = runwayDirections.indexWhere(_.runwayEnd.isEmpty)
//    val countRunwayDirectionsWithoutRunwayEnd = runwayDirections.count(_.runwayEnd.isEmpty)
//    println(s"$countRunwayDirectionsWithoutRunwayEnd of ${runwayDirections.length}; first is $firstRunwayDirectionWithoutRunwayEnd")

    val repository = AIXMRepository(airportHeliports, runways, runwayDirections)
//    repository.printAirportDetails("AH_0002432")
//    repository.printAirportDetails("AH_0005438")
//    repository.printAirportDetails("AH_0002750")
//    airportHeliports.filter(airportHeliport => Set("AH_0002432", "AH_0005438", "AH_0002750").contains(airportHeliport.gmlId)).foreach { airportHeliport =>
    airportHeliports.foreach { airportHeliport =>
//      println(s"\n${airportHeliport.icaoId.getOrElse(airportHeliport.gmlId)}:")
//      repository.printAirportDetails(airportHeliport.gmlId)
      repository.checkAirportRunwaysThrowaway(airportHeliport.icaoId.getOrElse(airportHeliport.gmlId), airportHeliport.gmlId)
    }
  }
}
