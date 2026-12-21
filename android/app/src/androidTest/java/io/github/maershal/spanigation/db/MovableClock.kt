package io.github.maershal.spanigation.db

import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Stands still until a test moves it. [zone] stands for the time zone of the phone and may change too. */
class MovableClock(local: String, @set:JvmName("moveToZone") @get:JvmName("zoneOfPhone") var zone: ZoneId) : Clock() {
    private var now = at(local)

    fun moveTo(local: String) {
        now = at(local)
    }

    override fun instant(): Instant = now

    override fun getZone(): ZoneId = zone

    override fun withZone(zone: ZoneId): Clock = MovableClock(LocalDateTime.ofInstant(now, zone).toString(), zone)

    private fun at(local: String) = LocalDateTime.parse(local).atZone(zone).toInstant()
}
