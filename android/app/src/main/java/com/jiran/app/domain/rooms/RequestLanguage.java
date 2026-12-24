package com.jiran.app.domain.rooms;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * E3.5: {@code parseSearchRequest} wants to know if a request is English ("en") or Malay ("ms"). The phone's language
 * says little about what a student types, so this looks for common Malay words. One such word is enough, because
 * students mix Malay with English ("bilik near UM"). It is only a hint for the AI and is never shown.
 */
public final class RequestLanguage {
    private static final Set<String> MALAY = new HashSet<>(Arrays.asList(
            "bilik", "rumah", "sewa", "bawah", "dekat", "dengan", "untuk", "dan", "yang", "nak", "cari", "saya", "ada",
            "boleh", "tak", "di", "ke", "dari", "minit", "lelaki", "perempuan", "sebulan", "bajet", "kurang", "lebih",
            "kecil", "sederhana", "utama", "memasak", "mesin", "perlu", "atau", "murah", "fakulti", "seksyen"));

    private RequestLanguage() { }

    public static String of(String text) {
        for (String word : text.toLowerCase(Locale.ROOT).split("[^\\p{L}]+")) {
            if (MALAY.contains(word)) {
                return "ms";
            }
        }
        return "en";
    }
}
