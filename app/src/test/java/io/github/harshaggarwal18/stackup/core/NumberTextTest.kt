package io.github.harshaggarwal18.stackup.core

import com.google.common.truth.Truth.assertThat
import java.math.BigDecimal
import org.junit.Test

class NumberTextTest {
    @Test fun acceptsDotOrComma() {
        assertThat(NumberText.parseDecimal("72.5")).isEqualTo(BigDecimal("72.5"))
        assertThat(NumberText.parseDecimal("72,5")).isEqualTo(BigDecimal("72.5"))
        assertThat(NumberText.parseDecimal(" 80 ")).isEqualTo(BigDecimal("80"))
        assertThat(NumberText.parseDecimal("1.25")).isEqualTo(BigDecimal("1.25"))
    }

    @Test fun refusesNonsense() {
        listOf("", "-5", "1e3", "NaN", "Infinity", "1.234", "abc", "1.2.3", "99999999").forEach {
            assertThat(NumberText.parseDecimal(it)).isNull()
        }
        assertThat(NumberText.parseWhole("12")).isEqualTo(12)
        assertThat(NumberText.parseWhole("-1")).isNull()
        assertThat(NumberText.parseWhole("100001")).isNull()
    }

    @Test fun plainTrimsZeros() {
        assertThat(NumberText.plain(BigDecimal("72.50"))).isEqualTo("72.5")
        assertThat(NumberText.plain(BigDecimal("100.00"))).isEqualTo("100")
        assertThat(NumberText.plain(BigDecimal("0"))).isEqualTo("0")
    }
}
