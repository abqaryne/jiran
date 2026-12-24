package com.jiran.app.domain.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class AiReportTest {
    private static String text(int length) { return new String(new char[length]).replace('\0', 'x'); }

    @Test public void storedNamesAreTheOnesInTheRules() {
        assertEquals("search_filters", AiFeature.SEARCH_FILTERS.stored);
        assertEquals("match_reasons", AiFeature.MATCH_REASONS.stored);
        assertEquals("contract_check", AiFeature.CONTRACT_CHECK.stored);
        for (AiFeature feature : AiFeature.values()) { assertEquals(feature, AiFeature.fromStored(feature.stored)); }
    }

    @Test public void theNoteNeedsOneToFiveHundredCharactersAfterTrimming() {
        assertFalse(AiReport.validNote(null));
        assertFalse(AiReport.validNote("  \n "));
        assertTrue(AiReport.validNote("a"));
        assertTrue(AiReport.validNote("  " + text(500) + "  "));
        assertFalse(AiReport.validNote(text(501)));
        assertThrows(IllegalArgumentException.class, () -> new AiReport(AiFeature.CONTRACT_CHECK, "c1", " "));
    }

    @Test public void theNoteIsTrimmed() {
        assertEquals("Clause 4", new AiReport(AiFeature.CONTRACT_CHECK, "c1", "  Clause 4 ").reason);
    }

    @Test public void aContractReportKeepsItsCheckId() {
        assertEquals("check_1", new AiReport(AiFeature.CONTRACT_CHECK, "check_1", "Wrong").outputId);
    }

    @Test public void aMatchOrSearchReportNeverCarriesAnId() {
        assertNull(new AiReport(AiFeature.MATCH_REASONS, "uidA_uidB", "Wrong").outputId);
        assertNull(new AiReport(AiFeature.SEARCH_FILTERS, "any", "Wrong").outputId);
    }

    @Test public void anIdTheRulesWouldRefuseIsLeftOut() {
        assertNull(new AiReport(AiFeature.CONTRACT_CHECK, "", "Wrong").outputId);
        assertNull(new AiReport(AiFeature.CONTRACT_CHECK, "a/b", "Wrong").outputId);
        assertNull(new AiReport(AiFeature.CONTRACT_CHECK, null, "Wrong").outputId);
    }
}
