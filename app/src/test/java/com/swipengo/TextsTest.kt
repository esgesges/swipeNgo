package com.swipengo

import com.swipengo.data.emailHash
import com.swipengo.ui.ageLabel
import com.swipengo.ui.dayLabel
import com.swipengo.ui.formatKm
import com.swipengo.ui.formatRange
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class TextsTest {
    private fun at(day: Int, hour: Int) = Calendar.getInstance().apply { clear(); set(2030, Calendar.MARCH, day, hour, 0) }.timeInMillis

    @Test fun ages() {
        assertEquals("20–30 anni", ageLabel(20, 30))
        assertEquals("Dai 18 anni", ageLabel(18, null))
        assertEquals("Fino a 25 anni", ageLabel(null, 25))
        assertEquals(null, ageLabel(null, null))
    }

    @Test fun days() {
        assertEquals("Oggi", dayLabel(at(31, 22), at(31, 9)))
        assertEquals("Domani", dayLabel(at(32, 1), at(31, 23)))
        assertEquals("Sab 9 mar", dayLabel(at(9, 12), at(1, 12)))
    }

    @Test fun nightOutReadsAsOneEvening() {
        assertEquals("Sab 9 mar, 21:00 – 02:00", formatRange(at(9, 21), at(10, 2)))
        assertEquals("Sab 9 mar, 21:00 – Lun 11 mar, 02:00", formatRange(at(9, 21), at(11, 2)))
    }

    @Test fun distances() {
        assertEquals("qui vicino", formatKm(0.0))
        assertEquals("300 m", formatKm(0.3))
        assertEquals("2,5 km", formatKm(2.5))
    }

    // Known SHA-256 of "anna@test.it", as the Worker computes it
    @Test fun contactHash() = assertEquals("fc60ad2c6210fdf11e34702731ec403b0ccaf2604d0e2b8bcf243f55873fa1cc", emailHash("  Anna@Test.it "))
}
