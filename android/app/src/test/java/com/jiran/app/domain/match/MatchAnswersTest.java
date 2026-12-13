package com.jiran.app.domain.match;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public final class MatchAnswersTest {
    private static MatchAnswers full() {
        MatchAnswers answers = new MatchAnswers();
        answers.sleep = MatchAnswers.Sleep.ELEVEN_TO_ONE.minutes;
        answers.cleanliness = 3;
        answers.noise = 0;
        answers.cooking = 4;
        answers.smoking = false;
        answers.pets = true;
        answers.budgetMinSen = 40000L;
        answers.budgetMaxSen = 60000L;
        return answers;
    }

    @Test public void fullAnswersRoundTripInTheShapeMatchJsReads() {
        Map<String, Object> fields = full().toFields();
        assertEquals(0L, fields.get("sleep"));
        assertEquals(3L, fields.get("cleanliness"));
        assertEquals(false, fields.get("smoking"));
        @SuppressWarnings("unchecked") Map<String, Object> budget = (Map<String, Object>) fields.get("budget");
        assertEquals(40000L, budget.get("minSen"));
        assertEquals(60000L, budget.get("maxSen"));
        MatchAnswers back = MatchAnswers.fromFields(fields);
        assertTrue(back.complete());
        assertEquals(Integer.valueOf(4), back.cooking);
        assertEquals(Boolean.TRUE, back.pets);
    }

    @Test public void draftKeepsOnlyAnsweredFieldsAndResumesAtTheFirstGap() {
        MatchAnswers draft = new MatchAnswers();
        draft.sleep = MatchAnswers.Sleep.BEFORE_11PM.minutes;
        draft.cleanliness = 2;
        assertEquals(2, draft.toFields().size());
        assertEquals(2, draft.answeredCount());
        assertEquals(2, draft.resumeIndex());
        assertFalse(draft.complete());
        assertEquals(MatchAnswers.QUESTIONS - 1, full().resumeIndex());
    }

    @Test public void outOfRangeValuesAreNeverWritten() {
        MatchAnswers bad = new MatchAnswers();
        bad.sleep = 1440;
        bad.cleanliness = 5;
        bad.noise = -1;
        bad.budgetMinSen = 70000L;
        bad.budgetMaxSen = 60000L;
        assertTrue(bad.toFields().isEmpty());
        assertFalse(MatchAnswers.validBudget(0L, 0L));
        assertTrue(MatchAnswers.validBudget(0L, 1L));
    }

    @Test public void storedValuesOfWrongTypeOrRangeAreAskedAgain() {
        Map<String, Object> stored = new HashMap<>();
        stored.put("sleep", 2000L);
        stored.put("cleanliness", 9L);
        stored.put("noise", "loud");
        stored.put("smoking", "no");
        Map<String, Object> budget = new HashMap<>();
        budget.put("minSen", 1.5);
        budget.put("maxSen", 60000L);
        stored.put("budget", budget);
        MatchAnswers answers = MatchAnswers.fromFields(stored);
        assertNull(answers.sleep);
        assertNull(answers.cleanliness);
        assertNull(answers.noise);
        assertNull(answers.smoking);
        assertNull(answers.budgetMinSen);
        assertEquals(0, answers.answeredCount());
    }

    @Test public void sleepChoiceMapsToTheNearestBedtimeOnTheClock() {
        assertEquals(1350, MatchAnswers.Sleep.BEFORE_11PM.minutes);
        assertEquals(MatchAnswers.Sleep.ELEVEN_TO_ONE, MatchAnswers.Sleep.fromMinutes(1430));
        assertEquals(MatchAnswers.Sleep.AFTER_1AM, MatchAnswers.Sleep.fromMinutes(180));
        assertEquals(MatchAnswers.Sleep.BEFORE_11PM, MatchAnswers.Sleep.fromMinutes(21 * 60));
    }
}
