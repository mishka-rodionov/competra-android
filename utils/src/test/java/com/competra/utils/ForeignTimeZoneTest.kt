package com.competra.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Подпись часового пояса соревнования — [foreignZoneOffset], [toUtcLabel]. */
class ForeignTimeZoneTest {

    private val moscow = ZoneId.of("Europe/Moscow")
    private val summer = Instant.parse("2026-06-14T09:00:00Z").toEpochMilli()
    private val winter = Instant.parse("2026-12-14T09:00:00Z").toEpochMilli()

    @Test
    fun `тот же пояс — уточнять нечего`() {
        assertNull(foreignZoneOffset(summer, moscow, moscow))
    }

    @Test
    fun `другое название, но то же время — уточнять нечего`() {
        assertNull(foreignZoneOffset(summer, moscow, ZoneId.of("Europe/Minsk")))
    }

    @Test
    fun `другое время — смещение пояса соревнования`() {
        assertEquals(ZoneOffset.ofHours(3), foreignZoneOffset(summer, moscow, ZoneId.of("Asia/Yekaterinburg")))
    }

    @Test
    fun `летнее время учитывается на дату соревнования`() {
        val helsinki = ZoneId.of("Europe/Helsinki")
        assertNull(foreignZoneOffset(summer, moscow, helsinki))
        assertEquals(ZoneOffset.ofHours(3), foreignZoneOffset(winter, moscow, helsinki))
    }

    @Test
    fun `подпись смещения`() {
        assertEquals("UTC", ZoneOffset.UTC.toUtcLabel())
        assertEquals("UTC+3", ZoneOffset.ofHours(3).toUtcLabel())
        assertEquals("UTC-4", ZoneOffset.ofHours(-4).toUtcLabel())
        assertEquals("UTC+5:30", ZoneOffset.ofHoursMinutes(5, 30).toUtcLabel())
    }
}
