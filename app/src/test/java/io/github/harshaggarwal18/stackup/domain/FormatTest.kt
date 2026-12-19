package io.github.harshaggarwal18.stackup.domain

import com.google.common.truth.Truth.assertThat
import io.github.harshaggarwal18.stackup.data.repo.SearchQuery
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.routines.parseRange
import org.junit.Test

class FormatTest {
    @Test fun durations() {
        assertThat(Fmt.parseDuration("90")).isEqualTo(90_000)
        assertThat(Fmt.parseDuration("1:30")).isEqualTo(90_000)
        assertThat(Fmt.parseDuration("1:02:03")).isEqualTo(3_723_000)
        assertThat(Fmt.parseDuration("1:75")).isNull()
        assertThat(Fmt.parseDuration("abc")).isNull()
        assertThat(Fmt.parseDuration("0")).isNull()
        assertThat(Fmt.duration(3_723_000)).isEqualTo("1:02:03")
        assertThat(Fmt.duration(65_000)).isEqualTo("1:05")
    }

    @Test fun repRanges() {
        assertThat(parseRange("8")).isEqualTo(8 to 8)
        assertThat(parseRange("8-12")).isEqualTo(8 to 12)
        assertThat(parseRange("12-8")).isNull()
        assertThat(parseRange("x")).isNull()
    }

    @Test fun searchQueryIsSafe() {
        assertThat(SearchQuery.fts("Tāḍāsana")).isEqualTo("tadasana*")
        assertThat(SearchQuery.fts("bench \"press\" OR*")).isEqualTo("bench* press* or*")
        assertThat(SearchQuery.fts("  ")).isNull()
    }
}
