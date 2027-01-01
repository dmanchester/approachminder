package com.dmanchester.approachminder.testsupport.types

import com.dmanchester.approachminder.positionreports.{AircraftCategory, HasPositionReportIdentifiers}

case class PositionReportIdentifiersWithSomeText(icao24: String, callsign: Option[String], timePosition: BigInt, category: AircraftCategory, text: String) extends HasPositionReportIdentifiers
