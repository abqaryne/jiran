package com.jiran.app.ui;

import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/** E10.2: WCAG 2.1 AA contrast of the colour tokens as they are used together. Ratios are listed in DESIGN.md. */
public class ContrastTest {
    private static final String[] TEXT = {
        "color_text_primary color_bg_surface", "color_text_primary color_bg_ground", "color_text_primary color_bg_fill",
        "color_text_secondary color_bg_surface", "color_text_secondary color_bg_ground",
        "color_text_secondary color_bg_fill", "color_text_on_brand color_brand_primary",
        "color_text_on_brand color_brand_pressed", "color_text_on_brand color_bg_ink",
        "color_brand_primary color_bg_surface", "color_brand_primary color_bg_ground",
        "color_brand_primary color_bg_fill", "color_brand_primary color_brand_tint",
        "color_brand_on_tint color_brand_tint_strong", "color_status_success_text color_status_success_bg",
        "color_status_warning_text color_status_warning_bg", "color_status_danger_text color_status_danger_bg",
        "color_status_danger_text color_bg_surface"};

    @Test public void textIsAtLeastFourPointFive() throws Exception {
        Map<String, String> tokens = tokens();
        for (String pair : TEXT) {
            String[] names = pair.split(" ");
            double ratio = ratio(resolve(tokens, names[0]), resolve(tokens, names[1]));
            System.out.printf(java.util.Locale.ROOT, "%s %.1f%n", pair, ratio);
            assertTrue(pair + " is " + ratio, ratio >= 4.5);
        }
    }

    @Test public void inputOutlineIsAtLeastThree() throws Exception {
        Map<String, String> tokens = tokens();
        assertTrue(ratio(resolve(tokens, "color_border_strong"), resolve(tokens, "color_bg_surface")) >= 3);
    }

    private static Map<String, String> tokens() throws Exception {
        Path file = Paths.get("src/main/res/values/colors.xml");
        Matcher match = Pattern.compile("<color name=\"([^\"]+)\">([^<]+)</color>")
                .matcher(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
        Map<String, String> tokens = new HashMap<>();
        while (match.find()) { tokens.put(match.group(1), match.group(2).trim()); }
        return tokens;
    }

    private static int resolve(Map<String, String> tokens, String name) {
        String value = tokens.get(name);
        while (value.startsWith("@color/")) { value = tokens.get(value.substring("@color/".length())); }
        return Integer.parseInt(value.substring(1), 16);
    }

    private static double ratio(int first, int second) {
        double a = luminance(first);
        double b = luminance(second);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private static double luminance(int rgb) {
        return 0.2126 * channel(rgb >> 16 & 255) + 0.7152 * channel(rgb >> 8 & 255) + 0.0722 * channel(rgb & 255);
    }

    private static double channel(int value) {
        double part = value / 255.0;
        return part <= 0.03928 ? part / 12.92 : Math.pow((part + 0.055) / 1.055, 2.4);
    }
}
