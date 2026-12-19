package io.github.harshaggarwal18.stackup.core

import com.google.common.truth.Truth.assertThat
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Test

class IdsAndDatesTest {
    @Test fun uuidV7Format() {
        val id = Ids.newId(1_700_000_000_000L)
        assertThat(id).matches("[0-9a-f]{8}-[0-9a-f]{4}-7[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")
        assertThat(id.substring(0, 8) + id.substring(9, 13)).isEqualTo("018bcfe56800") // 1.7e12 ms in hex
    }

    @Test fun idsAreUnique() {
        val ids = (1..10_000).map { Ids.newId(1L) }.toSet()
        assertThat(ids).hasSize(10_000)
    }

    @Test fun localDateUsesTheGivenZone() {
        val kolkata = ZoneId.of("Asia/Kolkata")
        // 23:30 UTC on 31 Dec is already 1 Jan in India.
        val ms = ZonedDateTime.of(2026, 12, 31, 23, 30, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
        assertThat(LocalDates.of(ms, kolkata)).isEqualTo("2027-01-01")
        assertThat(LocalDates.of(ms, ZoneId.of("UTC"))).isEqualTo("2026-12-31")
    }

    @Test fun dstDayIsStillOneDay() {
        val ny = ZoneId.of("America/New_York")
        val justAfterMidnight = ZonedDateTime.of(2026, 3, 8, 0, 30, 0, 0, ny).toInstant().toEpochMilli()
        val lateEvening = ZonedDateTime.of(2026, 3, 8, 23, 30, 0, 0, ny).toInstant().toEpochMilli()
        assertThat(LocalDates.of(justAfterMidnight, ny)).isEqualTo(LocalDates.of(lateEvening, ny))
    }
}
