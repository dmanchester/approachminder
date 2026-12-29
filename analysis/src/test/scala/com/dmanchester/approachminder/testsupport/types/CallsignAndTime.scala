package com.dmanchester.approachminder.testsupport.types

import com.dmanchester.approachminder.positionreports.HasCallsignAndTime

case class CallsignAndTime(callsign: Option[String], timePosition: BigInt) extends HasCallsignAndTime
