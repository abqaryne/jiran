package com.jiran.app.domain.rooms;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** E4.4: a stop name for reading. The timetable writes names in capitals behind a stop code; the data stays unchanged. */
public final class StopName {
    private static final Pattern CODE = Pattern.compile("^[A-Z]{2,3}\\d{2,5}\\s+");
    private static final Pattern WORD = Pattern.compile("\\p{L}+");
    private static final Set<String> CAPITALS = new HashSet<>(Arrays.asList("LRT", "MRT", "KTM", "BRT", "UM", "UIA",
            "UITM", "PJ", "KL", "SMK", "SK", "SJK", "PPUM", "UMMC", "FSKTM", "TNB", "II", "III", "IV"));
    private static final Set<String> SMALL = new HashSet<>(Arrays.asList("DAN", "DARI", "DI", "KE"));

    private StopName() { }

    public static String readable(String name) {
        String text = CODE.matcher(name.trim()).replaceFirst("");
        if (!text.equals(text.toUpperCase(Locale.ROOT))) { return text; }
        Matcher words = WORD.matcher(text);
        StringBuilder out = new StringBuilder();
        int end = 0;
        while (words.find()) {
            String word = words.group();
            out.append(text, end, words.start());
            boolean hasDigit = words.end() < text.length() && Character.isDigit(text.charAt(words.end()));
            if (CAPITALS.contains(word) || hasDigit) {
                out.append(word);
            } else if (SMALL.contains(word) && words.start() > 0) {
                out.append(word.toLowerCase(Locale.ROOT));
            } else {
                out.append(word.charAt(0)).append(word.substring(1).toLowerCase(Locale.ROOT));
            }
            end = words.end();
        }
        return out.append(text.substring(end)).toString();
    }
}
