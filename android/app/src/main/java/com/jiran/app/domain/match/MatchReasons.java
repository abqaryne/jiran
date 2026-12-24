package com.jiran.app.domain.match;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** FR3.2. An empty selection asks the UI to use the existing rule codes. */
public final class MatchReasons {
    public static final MatchReasons RULES = new MatchReasons(Collections.emptyList(), Collections.emptyList());

    public final List<String> profile;
    public final List<String> card;

    private MatchReasons(List<String> profile, List<String> card) {
        this.profile = Collections.unmodifiableList(profile);
        this.card = Collections.unmodifiableList(card);
    }

    /** Mirror checkAiReasons in match-reasons.js. Missing or conflicting provenance fails closed. */
    public static MatchReasons fromStored(Object generated, Object fallback, Object raw,
            List<MatchCandidate.Reason> codes) {
        if (!Boolean.TRUE.equals(generated) || !Boolean.FALSE.equals(fallback) || !(raw instanceof List<?>)
                || codes == null || codes.isEmpty()) {
            return RULES;
        }
        List<?> items = (List<?>) raw;
        if (items.size() < 2 || items.size() > 3) { return RULES; }
        List<String> lines = new ArrayList<>();
        for (Object item : items) {
            if (!(item instanceof String)) { return RULES; }
            String line = ((String) item).trim();
            if (line.isEmpty() || line.length() > 160) { return RULES; }
            for (int i = 0; i < line.length(); i++) {
                if (Character.isDigit(line.charAt(i))) { return RULES; }
            }
            lines.add(line);
        }
        boolean[] differences = new boolean[lines.size()];
        for (MatchCandidate.Reason code : codes) {
            String[] words = keywords(code.factor);
            if (words == null) { return RULES; }
            if (!"different".equals(code.code)) { continue; }
            boolean found = false;
            for (int i = 0; i < lines.size(); i++) {
                String lower = lines.get(i).toLowerCase(Locale.ROOT);
                for (String word : words) {
                    if (namesFactor(lower, word)) {
                        differences[i] = true;
                        found = true;
                        break;
                    }
                }
            }
            if (!found) { return RULES; }
        }
        // Keep a talking point even if the Worker put it last. Preserve the full text on the profile.
        int fit = -1;
        int difference = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (differences[i] && difference < 0) { difference = i; }
            if (!differences[i] && fit < 0) { fit = i; }
        }
        List<String> card = fit >= 0 && difference >= 0
                ? Arrays.asList(lines.get(fit), lines.get(difference)) : lines.subList(0, 2);
        return new MatchReasons(lines, card);
    }

    // Match stems at a word boundary so "different" cannot count as "rent".
    private static boolean namesFactor(String line, String word) {
        for (int i = line.indexOf(word); i >= 0; i = line.indexOf(word, i + 1)) {
            if (i == 0 || !Character.isLetter(line.charAt(i - 1))) { return true; }
        }
        return false;
    }

    // English and Malay FACTOR_WORDS from the Worker. The stored fields do not include a language.
    private static String[] keywords(String factor) {
        switch (factor) {
            case "sleep": return new String[]{"sleep", "bedtime", "bed time", "tidur"};
            case "cleanliness": return new String[]{"clean", "tidy", "bersih", "kebersihan", "kemas"};
            case "noise": return new String[]{"noise", "noisy", "quiet", "bunyi", "bising", "senyap"};
            case "cooking": return new String[]{"cook", "masak", "memasak"};
            case "smoking": return new String[]{"smok", "rokok", "merokok"};
            case "pets": return new String[]{"pet", "haiwan", "peliharaan"};
            case "budget": return new String[]{"budget", "rent", "spend", "bajet", "sewa", "belanja", "perbelanjaan"};
            default: return null;
        }
    }
}
