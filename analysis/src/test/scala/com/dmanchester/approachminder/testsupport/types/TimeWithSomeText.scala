package com.dmanchester.approachminder.testsupport.types

import com.dmanchester.approachminder.positionreports.HasTime

case class TimeWithSomeText(timePosition: BigInt, text: String) extends HasTime
