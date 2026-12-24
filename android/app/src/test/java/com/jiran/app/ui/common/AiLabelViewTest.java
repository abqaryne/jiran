package com.jiran.app.ui.common;

import static org.junit.Assert.assertEquals;

import com.jiran.app.R;
import com.jiran.app.domain.ai.AiFeature;
import org.junit.Test;

/** The touch area around the 26 dp label (here 1 dp = 1 px). */
public final class AiLabelViewTest {
    @Test public void eachLabelExplainsItsOwnFeature() {
        assertEquals(R.string.ai_help_search, AiLabelView.help(AiFeature.SEARCH_FILTERS));
        assertEquals(R.string.ai_help_contract, AiLabelView.help(AiFeature.CONTRACT_CHECK));
        assertEquals(R.string.ai_help_match, AiLabelView.help(AiFeature.MATCH_REASONS));
    }

    @Test public void aSmallLabelGetsACentredTouchArea() {
        assertEquals(89, AiLabelView.start(100, 126, 400, 48));
    }

    @Test public void theAreaMovesInsideTheParentAtTheEdges() {
        assertEquals(0, AiLabelView.start(0, 26, 60, 48));
        assertEquals(12, AiLabelView.start(34, 60, 60, 48));
    }

    @Test public void aLabelLongerThanTheMinimumKeepsItsSize() {
        assertEquals(10, AiLabelView.start(10, 130, 400, 48));
    }
}
