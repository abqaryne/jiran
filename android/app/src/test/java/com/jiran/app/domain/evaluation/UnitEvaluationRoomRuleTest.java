package com.jiran.app.domain.evaluation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.jiran.app.domain.listing.RoomPriceRule;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class UnitEvaluationRoomRuleTest {
    private final UnitEvaluationRoomRule rule = new UnitEvaluationRoomRule();
    private final List<UnitEvaluationRoomRule.Room> rooms = Arrays.asList(
            room("master", "master", 65000, "student-a"),
            room("medium", "medium", 50000, "student-b"),
            room("small", "small", 35000, null));

    @Test
    public void defaultSplitReusesListingWeightsAndRemainderRule() {
        Map<String, Long> split = rule.defaultSplit(150000, rooms);

        assertEquals(Long.valueOf(65000), split.get("master"));
        assertEquals(Long.valueOf(50000), split.get("medium"));
        assertEquals(Long.valueOf(35000), split.get("small"));
    }

    @Test
    public void exactRentAllocationAcceptsCompleteAndUnassignedRooms() {
        UnitEvaluationRoomRule.validate(150000, rooms);
        UnitEvaluationRoomRule.validate(100000, Arrays.asList(
                room("master", "master", 60000, null),
                room("small", "small", 40000, "")));
    }

    @Test
    public void rejectsRoomPricesBelowOrAboveTotalRent() {
        assertThrows(IllegalArgumentException.class, () -> UnitEvaluationRoomRule.validate(150000,
                Arrays.asList(room("master", "master", 65000, null),
                        room("medium", "medium", 50000, null),
                        room("small", "small", 34999, null))));
        assertThrows(IllegalArgumentException.class, () -> UnitEvaluationRoomRule.validate(150000,
                Arrays.asList(room("master", "master", 65000, null),
                        room("medium", "medium", 50000, null),
                        room("small", "small", 35001, null))));
    }

    @Test
    public void rejectsDuplicateMemberAssignmentsAcrossRooms() {
        assertThrows(IllegalArgumentException.class, () -> UnitEvaluationRoomRule.validate(100000,
                Arrays.asList(room("master", "master", 60000, "student-a"),
                        room("small", "small", 40000, "student-a"))));
    }

    @Test
    public void rejectsInvalidRoomsAndRent() {
        assertThrows(IllegalArgumentException.class, () -> UnitEvaluationRoomRule.validate(-1, rooms));
        assertThrows(IllegalArgumentException.class, () -> UnitEvaluationRoomRule.validate(0, null));
        assertThrows(IllegalArgumentException.class, () -> rule.defaultSplit(100, Arrays.asList(
                room("same", "master", 50, null), room("same", "small", 50, null))));
    }

    @Test
    public void defaultSplitUsesInjectedListingRuleAndRejectsWhitespaceUid() {
        UnitEvaluationRoomRule custom = new UnitEvaluationRoomRule(new RoomPriceRule());
        assertEquals(Long.valueOf(150000), custom.defaultSplit(150000,
                Collections.singletonList(room("room", "small", 0, null))).get("room"));
        assertThrows(IllegalArgumentException.class, () -> UnitEvaluationRoomRule.validate(100,
                Arrays.asList(room("a", "master", 50, " student"),
                        room("b", "small", 50, "student"))));
    }

    private static UnitEvaluationRoomRule.Room room(String id, String type, long priceSen, String assignedUid) {
        return new UnitEvaluationRoomRule.Room(id, type, priceSen, assignedUid);
    }
}
