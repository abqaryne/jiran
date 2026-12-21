package com.jiran.app.domain.match;

import java.util.HashMap;
import java.util.Map;

/**
 * FR3.1: the seven answers in the normalized shape that {@code backend/functions/src/match.js} reads
 * ({@code matchProfiles/{uid}.answers}). A field left null is a draft gap; match.js skips missing factors.
 */
public final class MatchAnswers {
    public static final int QUESTIONS = 7;
    public static final int SCALE_MAX = 4;

    /** The three sleep choices of the Figma frame "Questions · Sleep", stored as a representative bedtime. */
    public enum Sleep {
        BEFORE_11PM(22 * 60 + 30),
        ELEVEN_TO_ONE(0),
        AFTER_1AM(2 * 60);

        public final int minutes;

        Sleep(int minutes) { this.minutes = minutes; }

        /** Nearest choice on the 24-hour circle, so answers saved by other clients still show a choice. */
        public static Sleep fromMinutes(int minutes) {
            Sleep best = BEFORE_11PM;
            int bestDistance = Integer.MAX_VALUE;
            for (Sleep sleep : values()) {
                int delta = Math.abs(sleep.minutes - minutes);
                int distance = Math.min(delta, 1440 - delta);
                if (distance < bestDistance) {
                    best = sleep;
                    bestDistance = distance;
                }
            }
            return best;
        }
    }

    public Integer sleep;
    public Integer cleanliness;
    public Integer noise;
    public Integer cooking;
    public Boolean smoking;
    public Boolean pets;
    public Long budgetMinSen;
    public Long budgetMaxSen;

    public MatchAnswers copy() {
        MatchAnswers copy = new MatchAnswers();
        copy.sleep = sleep;
        copy.cleanliness = cleanliness;
        copy.noise = noise;
        copy.cooking = cooking;
        copy.smoking = smoking;
        copy.pets = pets;
        copy.budgetMinSen = budgetMinSen;
        copy.budgetMaxSen = budgetMaxSen;
        return copy;
    }

    public static boolean validSleep(Integer value) { return value != null && value >= 0 && value <= 1439; }

    public static boolean validScale(Integer value) { return value != null && value >= 0 && value <= SCALE_MAX; }

    public static boolean validBudget(Long min, Long max) {
        return min != null && max != null && min >= 0 && max > 0 && min <= max && max <= 9_007_199_254_740_991L;
    }

    /** True when the question at {@code index} (0 to 6) has a valid answer. */
    public boolean answered(int index) {
        switch (index) {
            case 0: return validSleep(sleep);
            case 1: return validScale(cleanliness);
            case 2: return validScale(noise);
            case 3: return validScale(cooking);
            case 4: return smoking != null;
            case 5: return pets != null;
            case 6: return validBudget(budgetMinSen, budgetMaxSen);
            default: throw new IllegalArgumentException("Question index");
        }
    }

    public int answeredCount() {
        int count = 0;
        for (int i = 0; i < QUESTIONS; i++) {
            if (answered(i)) { count++; }
        }
        return count;
    }

    public boolean complete() { return answeredCount() == QUESTIONS; }

    /** First unanswered question, or the last one when all are answered (to resume a draft). */
    public int resumeIndex() {
        for (int i = 0; i < QUESTIONS; i++) {
            if (!answered(i)) { return i; }
        }
        return QUESTIONS - 1;
    }

    /** Only valid answers go out; an invalid value never reaches Firestore. */
    public Map<String, Object> toFields() {
        Map<String, Object> fields = new HashMap<>();
        if (validSleep(sleep)) { fields.put("sleep", (long) sleep); }
        if (validScale(cleanliness)) { fields.put("cleanliness", (long) cleanliness); }
        if (validScale(noise)) { fields.put("noise", (long) noise); }
        if (validScale(cooking)) { fields.put("cooking", (long) cooking); }
        if (smoking != null) { fields.put("smoking", smoking); }
        if (pets != null) { fields.put("pets", pets); }
        if (validBudget(budgetMinSen, budgetMaxSen)) {
            Map<String, Object> budget = new HashMap<>();
            budget.put("minSen", budgetMinSen);
            budget.put("maxSen", budgetMaxSen);
            fields.put("budget", budget);
        }
        return fields;
    }

    /** Reads stored answers; a value of the wrong type or out of range is dropped, so that question is asked again. */
    public static MatchAnswers fromFields(Map<String, Object> fields) {
        MatchAnswers answers = new MatchAnswers();
        if (fields == null) { return answers; }
        answers.sleep = intOrNull(fields.get("sleep"));
        if (!validSleep(answers.sleep)) { answers.sleep = null; }
        answers.cleanliness = scaleOrNull(fields.get("cleanliness"));
        answers.noise = scaleOrNull(fields.get("noise"));
        answers.cooking = scaleOrNull(fields.get("cooking"));
        answers.smoking = fields.get("smoking") instanceof Boolean ? (Boolean) fields.get("smoking") : null;
        answers.pets = fields.get("pets") instanceof Boolean ? (Boolean) fields.get("pets") : null;
        Object budget = fields.get("budget");
        if (budget instanceof Map) {
            Object min = ((Map<?, ?>) budget).get("minSen");
            Object max = ((Map<?, ?>) budget).get("maxSen");
            Long minSen = min instanceof Long ? (Long) min : null;
            Long maxSen = max instanceof Long ? (Long) max : null;
            if (validBudget(minSen, maxSen)) {
                answers.budgetMinSen = minSen;
                answers.budgetMaxSen = maxSen;
            }
        }
        return answers;
    }

    private static Integer scaleOrNull(Object value) {
        Integer number = intOrNull(value);
        return validScale(number) ? number : null;
    }

    private static Integer intOrNull(Object value) {
        if (value instanceof Long && (Long) value >= Integer.MIN_VALUE && (Long) value <= Integer.MAX_VALUE) {
            return ((Long) value).intValue();
        }
        return value instanceof Integer ? (Integer) value : null;
    }
}
