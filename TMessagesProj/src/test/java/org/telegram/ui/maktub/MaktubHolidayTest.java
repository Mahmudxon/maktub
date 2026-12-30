package org.telegram.ui.maktub;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class MaktubHolidayTest {

    @Test
    public void newYearAcrossTheYearsEnd() {
        assertEquals(MaktubHoliday.NONE, MaktubHoliday.forDate(12, 24, 7, 1));
        assertEquals(MaktubHoliday.NEW_YEAR, MaktubHoliday.forDate(12, 25, 7, 1));
        assertEquals(MaktubHoliday.NEW_YEAR, MaktubHoliday.forDate(1, 7, 7, 1));
        assertEquals(MaktubHoliday.NONE, MaktubHoliday.forDate(1, 8, 7, 1));
    }

    @Test
    public void navroz() {
        assertEquals(MaktubHoliday.NONE, MaktubHoliday.forDate(3, 18, 7, 1));
        assertEquals(MaktubHoliday.NAVROZ, MaktubHoliday.forDate(3, 21, 7, 1));
        assertEquals(MaktubHoliday.NONE, MaktubHoliday.forDate(3, 26, 7, 1));
    }

    @Test
    public void hayitsByTheHijriCalendar() {
        assertEquals(MaktubHoliday.NONE, MaktubHoliday.forDate(5, 1, 9, 28));
        assertEquals(MaktubHoliday.RAMADAN, MaktubHoliday.forDate(5, 1, 9, 30));
        assertEquals(MaktubHoliday.RAMADAN, MaktubHoliday.forDate(5, 1, 10, 3));
        assertEquals(MaktubHoliday.NONE, MaktubHoliday.forDate(5, 1, 10, 4));
        assertEquals(MaktubHoliday.NONE, MaktubHoliday.forDate(5, 1, 12, 8));
        assertEquals(MaktubHoliday.QURBAN, MaktubHoliday.forDate(5, 1, 12, 10));
        assertEquals(MaktubHoliday.NONE, MaktubHoliday.forDate(5, 1, 12, 14));
    }

    @Test
    public void hayitComesBeforeNavrozOnTheSameDay() {
        assertEquals(MaktubHoliday.RAMADAN, MaktubHoliday.forDate(3, 20, 10, 1));
    }
}
