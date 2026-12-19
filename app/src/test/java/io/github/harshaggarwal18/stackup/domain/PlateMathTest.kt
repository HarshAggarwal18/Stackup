package io.github.harshaggarwal18.stackup.domain

import com.google.common.truth.Truth.assertThat
import io.github.harshaggarwal18.stackup.domain.analytics.PlateMath
import io.github.harshaggarwal18.stackup.domain.analytics.PlateMath.Plate
import io.github.harshaggarwal18.stackup.domain.analytics.PlateMath.Result
import org.junit.Test

class PlateMathTest {
    private val kg = PlateMath.KG_PLATES.map { Plate(it, 10) }

    @Test fun symmetricExactLoad() {
        val r = PlateMath.solve(100_000, 20_000, kg) as Result.Exact
        assertThat(r.perSide).containsExactly(25_000L, 15_000L).inOrder()
        assertThat(r.total).isEqualTo(100_000)
    }

    @Test fun fractionalPlates() {
        val r = PlateMath.solve(62_500, 20_000, kg) as Result.Exact
        assertThat(r.perSide.sum() * 2 + 20_000).isEqualTo(62_500)
        assertThat(r.perSide).containsExactly(20_000L, 1_250L)
    }

    @Test fun pounds() {
        val r = PlateMath.solve(135_000, 45_000, PlateMath.LB_PLATES.map { Plate(it, 10) }) as Result.Exact
        assertThat(r.perSide).containsExactly(45_000L)
    }

    @Test fun impossibleTargetsGiveNearestWithoutPretending() {
        val r = PlateMath.solve(61_000, 20_000, kg) as Result.NotPossible
        assertThat(r.below!!.total).isEqualTo(60_000)
        assertThat(r.above!!.total).isEqualTo(62_500)
        assertThat(PlateMath.solve(15_000, 20_000, kg)).isInstanceOf(Result.NotPossible::class.java)
        assertThat((PlateMath.solve(20_000, 20_000, kg) as Result.Exact).perSide).isEmpty()
    }

    @Test fun limitedPlatesAreRespected() {
        // Only one pair of 20s and two pairs of 10s: 100 kg needs 20+10+10 per side.
        val r = PlateMath.solve(100_000, 20_000, listOf(Plate(20_000, 1), Plate(10_000, 2))) as Result.Exact
        assertThat(r.perSide).containsExactly(20_000L, 10_000L, 10_000L)
        val tooHeavy = PlateMath.solve(200_000, 20_000, listOf(Plate(20_000, 1))) as Result.NotPossible
        assertThat(tooHeavy.below!!.total).isEqualTo(60_000)
        assertThat(tooHeavy.above).isNull()
    }
}
