package vn.tnt.gym.feature.cycling

import vn.tnt.gym.core.model.RidePoint
import kotlin.math.*

internal class RideTracker(private val rideId: String) {
    private var previous: RidePoint? = null
    private var lastSeen = -1L
    private var lastSignal = -1L
    private var breakRoute = true
    var metres = 0.0
        private set

    fun lostSignal() { breakRoute = true }

    fun accept(stamp: Long, lat: Double, lon: Double, accuracy: Float): RidePoint? {
        if (stamp <= lastSeen || lat !in -90.0..90.0 || lon !in -180.0..180.0 ||
            !accuracy.isFinite() || accuracy <= 0 || accuracy > 25) return null
        lastSeen = stamp
        if (stamp - lastSignal > 30_000) breakRoute = true
        val old = previous
        if (!breakRoute && old != null) {
            val dLat = Math.toRadians(lat - old.lat)
            val dLon = Math.toRadians(lon - old.lon)
            val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(old.lat)) *
                cos(Math.toRadians(lat)) * sin(dLon / 2).pow(2)
            val step = 12_742_000 * asin(sqrt(a.coerceIn(0.0, 1.0)))
            val noiseRadius = maxOf(4f, old.accuracy, accuracy)
            if (step < noiseRadius) {
                lastSignal = stamp
                return null
            }
            val seconds = (stamp - lastSignal) / 1000.0
            if (step > noiseRadius + 35 * seconds) return null
            metres += step
        }
        return RidePoint(rideId, stamp, lat, lon, accuracy, breakRoute).also {
            lastSignal = stamp
            previous = it
            breakRoute = false
        }
    }
}
