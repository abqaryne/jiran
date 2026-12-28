package com.jiran.app.domain.unit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.jiran.app.domain.group.TargetUnit;
import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.Person;
import com.jiran.app.domain.group.RentGroup.SplitOption;
import org.junit.Test;

public class EvaluationRulesTest {
    private final UnitEvaluation unit = EvaluationRules.create(" Fictional Residence ", "a", 150000, null, 1, 1, 1)
            .withId("e");

    @Test public void suggestedPricesFollowTheRoomSizesAndAddUpExactly() {
        assertEquals("Fictional Residence", unit.buildingName);
        assertEquals(65000, unit.rooms.get(0).priceSen);
        assertEquals(50000, unit.rooms.get(1).priceSen);
        assertEquals(35000, unit.rooms.get(2).priceSen);
        for (long rent = 100001; rent < 100040; rent++) {
            assertTrue(EvaluationRules.addsUp(EvaluationRules.create("B", "a", rent, 0L, 2, 1, 3)));
        }
    }

    @Test public void anEditedPriceThatDoesNotAddUpIsFound() {
        UnitEvaluation edited = EvaluationRules.price(unit, 0, 60000);
        assertFalse(EvaluationRules.addsUp(edited));
        assertEquals(145000, EvaluationRules.totalSen(edited));
        assertTrue(EvaluationRules.addsUp(EvaluationRules.price(edited, 2, 40000)));
        assertThrows(IllegalArgumentException.class, () -> EvaluationRules.price(unit, 0, 150001));
    }

    @Test public void aRoomHoldsOneMemberAndAMemberHoldsOneRoom() {
        UnitEvaluation picked = EvaluationRules.pick(unit, 0, "me");
        assertThrows(IllegalStateException.class, () -> EvaluationRules.pick(picked, 0, "other"));
        UnitEvaluation moved = EvaluationRules.pick(picked, 2, "me");
        assertNull(moved.rooms.get(0).assignedUid);
        assertEquals("small", moved.roomOf("me").type);
        assertNull(EvaluationRules.pick(moved, 2, "me").roomOf("me"));
    }

    @Test public void theFormNeedsABuildingRentAndRooms() {
        assertThrows(IllegalArgumentException.class, () -> EvaluationRules.create(" ", "a", 150000, null, 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> EvaluationRules.create("B", "a", 0, null, 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> EvaluationRules.create("B", "a", 150000, null, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> EvaluationRules.create("B", "a", 150000, null, 9, 0, 0));
    }

    @Test public void theGroupKeepsPickedRoomsOnlyWhenEveryoneFitsTheWholeRent() {
        RentGroup group = GroupRules.create(new Person("me", "Me", ""), "", 4);
        group.joinRequests.add(new Person("b", "B", ""));
        group = GroupRules.answer(group, "b", true);
        UnitEvaluation two = EvaluationRules.create("B", "a", 100000, null, 1, 0, 1).withId("two");
        two = EvaluationRules.price(EvaluationRules.price(two, 0, 60000), 1, 40000);
        two = EvaluationRules.pick(EvaluationRules.pick(two, 1, "me"), 0, "b");
        RentGroup kept = GroupRules.target(group, two);
        assertEquals(SplitOption.CUSTOM, kept.splitOption);
        assertEquals(40000, kept.member("me").priceSen);
        assertEquals("small", kept.member("me").roomType);
        // Three rooms for two people leave rent over, so the Group starts from the default split.
        RentGroup fresh = GroupRules.target(group, EvaluationRules.pick(EvaluationRules.pick(unit, 2, "me"), 0, "b"));
        assertEquals(SplitOption.ROOM_TYPE, fresh.splitOption);
        assertTrue(GroupRules.addsUp(fresh));
    }

    @Test public void theTargetUnitOfAGroupShowsOneRoomPerMemberAtTheAgreedPrice() {
        assertNull(EvaluationRules.shared(null));
        RentGroup group = GroupRules.create(new RentGroup.Person("me", "You", ""), "", 4);
        assertNull("No Target Unit", EvaluationRules.shared(group));
        UnitEvaluation unit = EvaluationRules.create("Fictional", "area", 120000, 50000L, 1, 1, 0).withId("e");
        UnitEvaluation shared = EvaluationRules.shared(GroupRules.target(group, unit));
        assertEquals("e", shared.id);
        assertEquals(1, shared.rooms.size());
        assertEquals(120000, shared.roomOf("me").priceSen);
        assertTrue(EvaluationRules.addsUp(shared));
        TargetUnit listing = new TargetUnit(TargetUnit.Source.LISTING, "l", "Fictional", 120000,
                java.util.Collections.singletonList("master"), 1);
        assertNull("A Listing is no Evaluation", EvaluationRules.shared(GroupRules.target(group, listing)));
    }
}
