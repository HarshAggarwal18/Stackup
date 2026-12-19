package io.github.harshaggarwal18.stackup.domain.timer

import io.github.harshaggarwal18.stackup.data.db.entity.RestTimerEntity
import io.github.harshaggarwal18.stackup.data.db.entity.TimerState

/**
 * Remaining rest, rebuilt from what was saved. Same boot: monotonic clock (immune to the person changing the time).
 * After a reboot the monotonic clock restarted, so the wall clock is the only reference left.
 */
object RestMath {
    fun remainingMs(t: RestTimerEntity, elapsedNow: Long, wallNow: Long, bootCount: Int): Long = when (t.state) {
        TimerState.RUNNING -> {
            val spent = if (t.bootCount == bootCount && elapsedNow >= t.startedElapsedMs) elapsedNow - t.startedElapsedMs
            else (wallNow - t.startedWallMs).coerceAtLeast(0)
            (t.durationMs - spent).coerceAtLeast(0)
        }
        TimerState.PAUSED -> t.pausedRemainingMs ?: 0
        TimerState.IDLE, TimerState.DONE -> 0
    }

    fun start(sessionId: String?, setId: String?, durationMs: Long, elapsedNow: Long, wallNow: Long, bootCount: Int) = RestTimerEntity(
        sessionId = sessionId, sessionSetId = setId, state = TimerState.RUNNING, durationMs = durationMs,
        startedWallMs = wallNow, startedElapsedMs = elapsedNow, bootCount = bootCount,
    )

    fun pause(t: RestTimerEntity, elapsedNow: Long, wallNow: Long, bootCount: Int): RestTimerEntity =
        if (t.state != TimerState.RUNNING) t else t.copy(state = TimerState.PAUSED, pausedRemainingMs = remainingMs(t, elapsedNow, wallNow, bootCount))

    fun resume(t: RestTimerEntity, elapsedNow: Long, wallNow: Long, bootCount: Int): RestTimerEntity =
        if (t.state != TimerState.PAUSED) t
        else start(t.sessionId, t.sessionSetId, t.pausedRemainingMs ?: 0, elapsedNow, wallNow, bootCount)

    /** Adds (or removes) time. Going to zero or below ends the rest. */
    fun adjust(t: RestTimerEntity, deltaMs: Long, elapsedNow: Long, wallNow: Long, bootCount: Int): RestTimerEntity {
        val left = remainingMs(t, elapsedNow, wallNow, bootCount) + deltaMs
        return when {
            t.state != TimerState.RUNNING && t.state != TimerState.PAUSED -> t
            left <= 0 -> t.copy(state = TimerState.IDLE, pausedRemainingMs = null)
            t.state == TimerState.PAUSED -> t.copy(pausedRemainingMs = left)
            else -> t.copy(durationMs = t.durationMs + deltaMs)
        }
    }
}
