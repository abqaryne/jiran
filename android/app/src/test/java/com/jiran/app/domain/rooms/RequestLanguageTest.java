package com.jiran.app.domain.rooms;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class RequestLanguageTest {
    @Test public void malayAndMixedRequestsAreMalay() {
        for (String text : new String[]{"bilik sederhana dekat Kerinchi bawah RM500", "BILIK near UM",
            "nak parking, max 25 minit", "Pantai Dalam, untuk perempuan"}) {
            assertEquals(text, "ms", RequestLanguage.of(text));
        }
    }

    @Test public void otherRequestsAreEnglish() {
        for (String text : new String[]{"quiet room near UM under RM550", "Pantai Dalam or Kerinchi", "RM500", "",
            "discount for a dining room"}) {
            assertEquals(text, "en", RequestLanguage.of(text));
        }
    }
}
