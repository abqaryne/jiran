package com.jiran.app.domain.unit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.Person;
import com.jiran.app.domain.group.TargetUnit;
import java.util.Arrays;
import java.util.HashSet;
import org.junit.Test;

public class UnitComparisonTest {
    private final TargetUnit listing = new TargetUnit(TargetUnit.Source.LISTING, "l", "L", 165000,
            Arrays.asList("master", "medium", "small"), 3);

    @Test public void theLowestValueIsMarkedAndTiesShareIt() {
        assertEquals(new HashSet<>(Arrays.asList(1)), UnitComparison.lowest(Arrays.asList(3L, 1L, 2L)));
        assertEquals(new HashSet<>(Arrays.asList(0, 2)), UnitComparison.lowest(Arrays.asList(1L, 5L, 1L)));
    }

    @Test public void nothingIsMarkedWithoutARealDifference() {
        assertTrue(UnitComparison.lowest(Arrays.asList(4L, 4L, 4L)).isEmpty());
        assertTrue(UnitComparison.lowest(Arrays.asList(4L, null)).isEmpty());
        assertTrue(UnitComparison.lowest(Arrays.asList(null, null)).isEmpty());
        assertEquals(new HashSet<>(Arrays.asList(2)), UnitComparison.lowest(Arrays.asList(null, 4L, 3L)));
    }

    @Test public void anEvaluationShowsThePriceOfThePickedRoom() {
        UnitEvaluation unit = EvaluationRules.create("B", "a", 150000, null, 1, 1, 1);
        assertNull(UnitComparison.price(unit, "me"));
        unit = EvaluationRules.pick(EvaluationRules.price(unit, 2, 36000), 2, "me");
        assertEquals(Long.valueOf(36000), UnitComparison.price(unit, "me"));
    }

    @Test public void aListingShowsTheAgreedPriceOrTheDefaultSplit() {
        RentGroup group = GroupRules.create(new Person("me", "Me", ""), "", 4);
        group.joinRequests.add(new Person("b", "B", ""));
        group = GroupRules.answer(group, "b", true);
        assertNull(UnitComparison.price(listing, null, "me"));
        assertEquals(165000, UnitComparison.price(listing, group, "me") + UnitComparison.price(listing, group, "b"));
        RentGroup agreed = GroupRules.customPrice(GroupRules.target(group, listing), "me", 70000);
        assertEquals(Long.valueOf(70000), UnitComparison.price(listing, agreed, "me"));
    }
}
