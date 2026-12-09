package vn.tnt.gym

import org.junit.Assert.*
import org.junit.Test
import vn.tnt.gym.feature.cycling.RideTracker

class RideTrackerTest {
    @Test fun followsBendsAndIgnoresNoise() {
        val tracker = RideTracker("ride")
        assertTrue(tracker.accept(1000, 0.0, 0.0, 5f)!!.newSegment)
        assertNull(tracker.accept(2000, 0.00001, 0.0, 5f))
        assertNull(tracker.accept(3000, 10.0, 0.0, 5f))
        assertNull(tracker.accept(4000, 0.001, 0.0, 60f))
        assertFalse(tracker.accept(11000, 0.001, 0.0, 5f)!!.newSegment)
        assertFalse(tracker.accept(21000, 0.001, 0.001, 5f)!!.newSegment)
        assertEquals(222.39, tracker.metres, 0.1)
    }

    @Test fun splitsTrackAfterGapOrDisabledGps() {
        val tracker = RideTracker("ride")
        tracker.accept(1000, 0.0, 0.0, 5f)
        assertTrue(tracker.accept(61000, 0.01, 0.0, 5f)!!.newSegment)
        assertNull(tracker.accept(60000, 0.0, 0.0, 5f))
        tracker.lostSignal()
        assertTrue(tracker.accept(62000, 0.02, 0.0, 5f)!!.newSegment)
        assertEquals(0.0, tracker.metres, 0.0)
    }
}
