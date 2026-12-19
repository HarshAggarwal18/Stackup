package io.github.harshaggarwal18.stackup.core

import com.google.common.truth.Truth.assertThat
import java.math.BigDecimal
import java.math.RoundingMode
import org.junit.Test

class UnitsTest {
    @Test fun kgIsExact() {
        assertThat(Units.massToMg(BigDecimal("72.5"), MassUnit.KG)).isEqualTo(72_500_000L)
        assertThat(Units.mgToMass(72_500_000L, MassUnit.KG).compareTo(BigDecimal("72.5"))).isEqualTo(0)
    }

    @Test fun poundUsesLegalDefinition() {
        assertThat(Units.massToMg(BigDecimal.ONE, MassUnit.LB)).isEqualTo(453_592L) // 453592.37 rounds half-even
        assertThat(Units.massToMg(BigDecimal("100"), MassUnit.LB)).isEqualTo(45_359_237L)
    }

    @Test fun everyHundredthRoundTripsInBothUnits() {
        // 0.00 .. 1000.00 in 0.01 steps: storing and reading back never changes a typed value.
        for (x100 in 0..100_000) {
            val v = BigDecimal.valueOf(x100.toLong(), 2)
            for (unit in MassUnit.entries) {
                val back = Units.mgToMass(Units.massToMg(v, unit), unit).setScale(2, RoundingMode.HALF_EVEN)
                assertThat(back.compareTo(v)).isEqualTo(0)
            }
        }
    }

    @Test fun sameUnitDisplayShowsWhatWasTyped() {
        val typed = EnteredMass.of(BigDecimal("45"), MassUnit.LB)
        assertThat(MassFormat.value(typed.milligrams, MassUnit.LB, typed)).isEqualTo("45")
        assertThat(MassFormat.value(typed.milligrams, MassUnit.KG, typed)).isEqualTo("20.4")
    }

    @Test fun otherUnitDisplayRoundsHalfEvenToTenths() {
        assertThat(MassFormat.value(20_000_000L, MassUnit.LB)).isEqualTo("44.1")
        assertThat(MassFormat.withUnit(100_000_000L, MassUnit.KG)).isEqualTo("100 kg")
    }

    @Test fun lengthAndDistance() {
        assertThat(Units.lengthToUm(BigDecimal("1"), LengthUnit.IN)).isEqualTo(25_400L)
        assertThat(Units.umToLength(812_800L, LengthUnit.IN).setScale(1, RoundingMode.HALF_EVEN))
            .isEqualTo(BigDecimal("32.0"))
        assertThat(Units.distanceToMm(BigDecimal("1"), DistanceUnit.MI)).isEqualTo(1_609_344L)
        assertThat(Units.mmToDistance(5_000_000L, DistanceUnit.KM).compareTo(BigDecimal("5"))).isEqualTo(0)
    }

    @Test fun volumeSumsDoNotDrift() {
        // 1000 sets of 0.1 lb summed in milligrams equal 100 lb exactly when displayed.
        val one = Units.massToMg(BigDecimal("0.1"), MassUnit.LB)
        val total = (1..1000).sumOf { one }
        assertThat(MassFormat.value(total, MassUnit.LB)).isEqualTo("100")
    }
}
