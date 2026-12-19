package io.github.harshaggarwal18.stackup.domain

import com.google.common.truth.Truth.assertThat
import io.github.harshaggarwal18.stackup.data.db.entity.TimerState
import io.github.harshaggarwal18.stackup.domain.timer.RestMath
import org.junit.Test

class RestMathTest {
    private val t0 = RestMath.start("s", "set", 90_000, elapsedNow = 1_000, wallNow = 1_000_000, bootCount = 3)

    @Test fun sameBootUsesMonotonicClockEvenIfWallClockJumps() {
        assertThat(RestMath.remainingMs(t0, elapsedNow = 31_000, wallNow = 999_999_999, bootCount = 3)).isEqualTo(60_000)
    }

    @Test fun afterRebootFallsBackToWallClock() {
        assertThat(RestMath.remainingMs(t0, elapsedNow = 500, wallNow = 1_040_000, bootCount = 4)).isEqualTo(50_000)
        assertThat(RestMath.remainingMs(t0, elapsedNow = 500, wallNow = 2_000_000, bootCount = 4)).isEqualTo(0)
    }

    @Test fun pauseResumeKeepsRemaining() {
        val p = RestMath.pause(t0, 21_000, 0, 3)
        assertThat(p.state).isEqualTo(TimerState.PAUSED)
        assertThat(RestMath.remainingMs(p, 999_999, 0, 3)).isEqualTo(70_000)
        val r = RestMath.resume(p, 100_000, 5, 3)
        assertThat(RestMath.remainingMs(r, 110_000, 5, 3)).isEqualTo(60_000)
    }

    @Test fun adjustAddsAndEndsAtZero() {
        assertThat(RestMath.remainingMs(RestMath.adjust(t0, 15_000, 1_000, 0, 3), 1_000, 0, 3)).isEqualTo(105_000)
        assertThat(RestMath.adjust(t0, -120_000, 1_000, 0, 3).state).isEqualTo(TimerState.IDLE)
    }
}
