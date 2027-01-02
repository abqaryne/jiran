package com.jiran.app.domain.rooms;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class StopNameTest {
    @Test public void timetableCapitalsBecomeReadable() {
        assertEquals("Tiara Damansara (Selatan)", StopName.readable("TIARA DAMANSARA (SELATAN)"));
        assertEquals("Fakulti Undang-Undang UM", StopName.readable("KL2137 FAKULTI UNDANG-UNDANG UM"));
        assertEquals("Fakulti Perniagaan dan Perakaunan", StopName.readable("FAKULTI PERNIAGAAN DAN PERAKAUNAN"));
    }

    @Test public void shortNamesStayInCapitals() {
        assertEquals("LRT Universiti (Timur)", StopName.readable("KL1440 LRT UNIVERSITI (TIMUR)"));
        assertEquals("UIA PJ (Barat)", StopName.readable("UIA PJ (BARAT)"));
        assertEquals("SMK Sultan Abd Samad", StopName.readable("SMK SULTAN ABD SAMAD"));
    }

    @Test public void otherNamesStayAsTheyAre() {
        assertEquals("Kolej Kediaman 12", StopName.readable("Kolej Kediaman 12"));
        assertEquals("KL1440", StopName.readable("KL1440"));
        assertEquals("FSKTM", StopName.readable("FSKTM"));
    }
}
