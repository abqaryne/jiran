package com.jiran.app.domain.request;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import org.junit.Test;

public final class RequestMessageTest {
    @Test public void messageIsRequiredAndAtMostThreeHundredCharacters() {
        assertFalse(RequestMessage.valid(null));
        assertFalse(RequestMessage.valid("   \n "));
        assertTrue(RequestMessage.valid("Is it still available?"));
        assertTrue(RequestMessage.valid(String.join("", Collections.nCopies(300, "a"))));
        assertFalse(RequestMessage.valid(String.join("", Collections.nCopies(301, "a"))));
        assertFalse(RequestMessage.valid("Hi\u0000there"));
    }

    @Test public void spacesAreTidiedBeforeSaving() {
        assertEquals("Can I view this week?", RequestMessage.clean("  Can I\n view   this week?  "));
    }
}
