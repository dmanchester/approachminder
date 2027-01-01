package com.dmanchester.approachminder.testsupport.data

import com.dmanchester.approachminder.airports.RunwayAndReferencePoint
import com.dmanchester.approachminder.geo.LongLatAlt
import com.dmanchester.approachminder.testsupport.data.Airports.{oak, sfo}

object SFOAndOAKConstructs {

  // Points K - Q are laid out as follows; the runway at lower-left is SFO's 10L/28R; the one at upper-right is OAK's 12/30:
  //
  //                 P
  //                / \
  //               /   /\
  //              /    \ \
  //             /      \Q\
  //            O        \ \
  // L---K     /          \/
  //  \       /
  //   /\    /
  //   \M\  /
  //    \ \
  //     \N\
  //      \/
  //
  // So, L-M-N is an approach and landing on SFO's 10L, and O-P-Q is one on OAK's 12.

  val pointK = LongLatAlt(-122.3953887, 37.6309182, 40.0)
  val pointL = LongLatAlt(-122.3978134, 37.6307143, 30.0)
  val pointM = LongLatAlt(-122.3913976, 37.6279783, 20.0)
  val pointN = LongLatAlt(-122.3577305, 37.6138547, 10.0)
  val pointO = LongLatAlt(-122.3069331, 37.6825065, 100.0)
  val pointP = LongLatAlt(-122.2443625, 37.7216562, 50.0)
  val pointQ = LongLatAlt(-122.2303292, 37.7121848, 15.0)

  // Every runway at SFO and OAK, each with its opposite runway's threshold center as the reference point, as in the
  // pipeline.
  val runwaysAndReferencePoints: Seq[RunwayAndReferencePoint] = (sfo.runways :++ oak.runways).map { runway =>
    RunwayAndReferencePoint(runway, runway.opposite.thresholdCenter)
  }
}
