package io.github.harshaggarwal18.stackup.core

import android.os.SystemClock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Every clock the app reads goes through here, so tests can control time. */
interface TimeSource {
    /** Wall clock, epoch milliseconds. Can jump when the person changes the time. */
    fun nowMillis(): Long
    /** Monotonic milliseconds since boot. Never jumps; resets on reboot. */
    fun elapsedRealtime(): Long
    fun zone(): ZoneId
}

object SystemTimeSource : TimeSource {
    override fun nowMillis(): Long = System.currentTimeMillis()
    override fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()
    override fun zone(): ZoneId = ZoneId.systemDefault()
}

object LocalDates {
    /** The calendar day an instant falls on in [zone], as stored in local_date columns (ISO yyyy-MM-dd). */
    fun of(epochMs: Long, zone: ZoneId): String = Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate().toString()

    fun parse(isoDate: String): LocalDate = LocalDate.parse(isoDate)
}
