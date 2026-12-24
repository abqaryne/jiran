package com.jiran.app.domain.profile;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.jiran.app.domain.profile.StageView.Item;
import com.jiran.app.domain.profile.StageView.Stage;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public final class StageViewTest {
    private static OwnProfile profile(String phone, boolean shared) {
        return OwnProfile.fromFields(Map.of("initials", "M.L.", "faculty", "fsktm", "year", 2L, "lifestyleTags",
                        Arrays.asList("tidy", 7)),
                Map.of("fullName", "Mei Ling Tan", "budgetMinSen", 40000L, "budgetMaxSen", 60000L,
                        "privacy", Map.of("showPhoneToConnections", shared)),
                Collections.singletonMap("phoneNumber", phone));
    }

    private static Set<Item> shown(Stage stage, OwnProfile profile) {
        Set<Item> items = EnumSet.noneOf(Item.class);
        for (Item item : Item.values()) {
            if (StageView.shown(stage, item, profile)) { items.add(item); }
        }
        return items;
    }

    @Test public void beforeAConnectionOnlyInitialsStudyAndTagsAreShown() {
        Set<Item> open = EnumSet.of(Item.INITIALS, Item.STUDY, Item.TAGS);
        assertEquals(open, shown(Stage.MATCH, profile("0123456789", true)));
        assertEquals(open, shown(Stage.REQUEST, profile("0123456789", true)));
    }

    @Test public void aConnectionSeesThePhoneOnlyWhileItIsShared() {
        assertFalse(shown(Stage.CONNECTION, profile("0123456789", false)).contains(Item.PHONE));
        assertTrue(shown(Stage.CONNECTION, profile("0123456789", true)).contains(Item.PHONE));
        assertFalse(shown(Stage.CONNECTION, profile("", true)).contains(Item.PHONE));
        assertTrue(shown(Stage.CONNECTION, profile("", false)).contains(Item.FIRST_NAME));
    }

    @Test public void housematesSeeTheNumberOnlyWhileItIsSharedAndNobodySeesTheBudget() {
        assertFalse(shown(Stage.HOUSEHOLD, profile("0123456789", false)).contains(Item.PHONE));
        assertTrue(shown(Stage.HOUSEHOLD, profile("0123456789", true)).contains(Item.PHONE));
        for (Stage stage : Stage.values()) {
            assertFalse(shown(stage, profile("0123456789", true)).contains(Item.BUDGET));
        }
    }

    @Test public void missingFieldsReadAsNotSharedAndOddTagsAreDropped() {
        OwnProfile empty = OwnProfile.fromFields(null, null, null);
        assertFalse(empty.phoneShared);
        assertEquals("", empty.phone);
        assertNull(empty.budgetMinSen);
        assertEquals(Collections.singletonList("tidy"), profile("", false).tags);
        assertEquals("Mei", profile("", false).firstName());
    }

    @Test public void phoneNumbersAreCleanedAndBadOnesRefused() {
        assertEquals("0123456789", PhoneNumber.clean(" 012-345 6789 "));
        assertEquals("+60123456789", PhoneNumber.clean("+60 12-345 6789"));
        assertNull(PhoneNumber.clean("12345"));
        assertNull(PhoneNumber.clean("call me"));
        assertNull(PhoneNumber.clean(null));
    }

    @Test public void budgetGoesBackToWhatTheFieldAccepts() {
        assertEquals("450", Ringgit.toInput(45000L));
        assertEquals("450.50", Ringgit.toInput(45050L));
        assertEquals("", Ringgit.toInput(null));
    }
}
