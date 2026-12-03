package com.example.finalwork.core.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DateUtilsTest {
    @Test
    fun formatMinuteOfDayPadsHoursAndMinutes() {
        assertEquals("00:00", DateUtils.formatMinuteOfDay(0))
        assertEquals("09:00", DateUtils.formatMinuteOfDay(540))
        assertEquals("23:59", DateUtils.formatMinuteOfDay(1439))
    }
}
