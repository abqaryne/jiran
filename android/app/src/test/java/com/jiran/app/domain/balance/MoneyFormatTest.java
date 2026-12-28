package com.jiran.app.domain.balance;

import static org.junit.Assert.assertEquals;

import java.util.Collections;
import org.junit.Test;

public class MoneyFormatTest {

    @Test
    public void formatsWholeAndFractionalRinggit() {
        assertEquals("RM 0", MoneyFormat.ringgit(0L));
        assertEquals("RM 1,500", MoneyFormat.ringgit(150000L));
        assertEquals("RM 33.34", MoneyFormat.ringgit(3334L));
        assertEquals("RM 5.05", MoneyFormat.ringgit(505L));
        assertEquals("-RM 12.50", MoneyFormat.ringgit(-1250L));
    }

    @Test
    public void memberLabelHidesPersonalDataForOccupantsWithoutAccount() {
        assertEquals("You", MoneyFormat.memberLabel("u1", "u1"));
        assertEquals("Occupant of the Master room", MoneyFormat.memberLabel("occupant_master", "u1"));
        assertEquals("Occupant of the Medium room", MoneyFormat.memberLabel("occupant_medium", "u1"));
        assertEquals("Occupant of the Small room", MoneyFormat.memberLabel("occupant_small__r3", "u1"));
        assertEquals("Occupant of the Small 2 room", MoneyFormat.memberLabel(
                "occupant_small__r5", "u1", Collections.singletonMap("occupant_small__r5", "Small 2")));
        assertEquals("Housemate u234", MoneyFormat.memberLabel("u23456", "u1"));
    }
}
