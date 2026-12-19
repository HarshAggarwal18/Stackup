package io.github.harshaggarwal18.stackup.data.repo

import io.github.harshaggarwal18.stackup.core.TimeSource
import java.time.ZoneId

class FakeTime(var now: Long = 1_766_000_000_000L, var elapsed: Long = 5_000_000L, val zoneId: ZoneId = ZoneId.of("Asia/Kolkata")) : TimeSource {
    override fun nowMillis() = now
    override fun elapsedRealtime() = elapsed
    override fun zone(): ZoneId = zoneId
    fun advance(ms: Long) { now += ms; elapsed += ms }
}
