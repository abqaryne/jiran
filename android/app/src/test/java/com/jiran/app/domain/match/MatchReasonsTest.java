package com.jiran.app.domain.match;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class MatchReasonsTest {
    private final List<MatchCandidate.Reason> codes = Arrays.asList(
            new MatchCandidate.Reason("sleep", "similar"), new MatchCandidate.Reason("noise", "different"));
    private final List<String> lines = Arrays.asList("Your sleep times match.", "You differ on noise.");

    @Test public void onlyExplicitAiSuccessGetsLabelledText() {
        assertEquals(lines, MatchReasons.fromStored(true, false, lines, codes).profile);
        for (Object generated : Arrays.asList(null, false, "true", 1)) {
            assertSame(MatchReasons.RULES, MatchReasons.fromStored(generated, false, lines, codes));
        }
        for (Object fallback : Arrays.asList(null, true, "false", 0)) {
            assertSame(MatchReasons.RULES, MatchReasons.fromStored(true, fallback, lines, codes));
        }
    }

    @Test public void malformedOutputUsesCodes() {
        for (Object raw : Arrays.asList(null, "noise", Collections.emptyList(), Collections.singletonList("noise"),
                Arrays.asList("noise", "sleep", "sleep", "sleep"), Arrays.asList("noise", null),
                Arrays.asList("noise", 3), Arrays.asList("noise", "  "), Arrays.asList("noise", "Score 90%"),
                Arrays.asList("noise", new String(new char[161]).replace('\0', 'x')))) {
            assertSame(MatchReasons.RULES, MatchReasons.fromStored(true, false, raw, codes));
        }
        assertSame(MatchReasons.RULES, MatchReasons.fromStored(true, false, lines, Collections.emptyList()));
    }

    @Test public void everyDifferenceMustBeNamed() {
        List<MatchCandidate.Reason> both = Arrays.asList(codes.get(1), new MatchCandidate.Reason("budget", "different"));
        assertSame(MatchReasons.RULES, MatchReasons.fromStored(true, false,
                Arrays.asList("Similar sleep.", "Different noise preferences."), both));
        assertEquals(2, MatchReasons.fromStored(true, false,
                Arrays.asList("Similar sleep.", "Different noise and rent preferences."), both).profile.size());
    }

    @Test public void cardKeepsMalayDifferenceAndProfileKeepsAllThree() {
        List<String> ms = Arrays.asList("Waktu tidur serupa.", "Anda tidur pada waktu yang sama.",
                "Bincangkan perbezaan dari segi bunyi.");
        MatchReasons selected = MatchReasons.fromStored(true, false, ms, codes);
        assertEquals(Arrays.asList(ms.get(0), ms.get(2)), selected.card);
        assertEquals(ms, selected.profile);
    }

    @Test public void scoreAndReasonsSurviveRequestAndUnscoredMatchHidesText() {
        MatchReasons ai = MatchReasons.fromStored(true, false, lines, codes);
        MatchCandidate match = candidate(8765, ai).withMine(MatchCandidate.Side.REQUESTED);
        assertEquals(Integer.valueOf(8765), match.scoreBasisPoints);
        assertEquals(Integer.valueOf(88), match.scorePercent());
        assertEquals(lines, match.aiReasons.card);
        assertEquals(codes, match.reasons);
        assertSame(MatchReasons.RULES, candidate(null, ai).aiReasons);
        assertEquals(Integer.valueOf(8765), candidate(8765, MatchReasons.RULES).scoreBasisPoints);
    }

    @Test public void scoreWriterRuleOnlyAndNullScoreBothUseSafeFallback() {
        // Aaron's PR #81 writes rule prose with aiGenerated=false and fallbackUsed=true for scored Matches.
        assertSame(MatchReasons.RULES, MatchReasons.fromStored(false, true,
                Arrays.asList("You are alike on sleep time.", "You differ on noise, so talk about it before you move in."), codes));
        // scoreFields omits the score and writes an empty aiReasons array for insufficient_data.
        assertSame(MatchReasons.RULES, MatchReasons.fromStored(false, false, Collections.emptyList(), codes));
    }

    private MatchCandidate candidate(Integer score, MatchReasons ai) {
        return new MatchCandidate("a_b", "b", "B", "", 0, null, score, null, codes,
                MatchCandidate.Side.NONE, MatchCandidate.Side.NONE, "", 0, ai);
    }
}
