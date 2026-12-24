package com.jiran.app.data;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public final class OccupancyChangeTest {
    private static RoomAllocation room(String id, String occupant, boolean occupied) {
        return new RoomAllocation(id, "small", 45000, occupied, occupant);
    }

    @Test public void onlyTheLastVacantRoomClosesTheListing() {
        List<RoomAllocation> two = Arrays.asList(room("a", null, false), room("b", null, false), room("c", "x", true));
        assertFalse(OccupancyChange.plan(two, "a", "me").lastVacant);
        List<RoomAllocation> one = Arrays.asList(room("a", null, false), room("c", null, true));
        assertTrue(OccupancyChange.plan(one, "a", "me").lastVacant);
        assertTrue(OccupancyChange.plan(one, "a", null).lastVacant);
    }

    @Test public void refusesAnOccupiedOrMissingRoomAndAPersonWhoAlreadyHasOne() {
        List<RoomAllocation> rooms = Arrays.asList(room("a", null, false), room("b", "me", true));
        assertNull(OccupancyChange.plan(rooms, "b", "other"));
        assertNull(OccupancyChange.plan(rooms, "gone", "other"));
        assertNull(OccupancyChange.plan(Collections.emptyList(), "a", null));
        assertNull(OccupancyChange.plan(rooms, "a", "me"));
        assertFalse(OccupancyChange.plan(Arrays.asList(room("a", null, false), room("b", null, true),
                room("c", null, false)), "a", null).lastVacant);
    }

    @Test public void aMoveInNeedsANamedOccupant() {
        assertTrue(new RoomAllocation("a", "small", 1, true, "me", true).movedIn);
        assertThrows(IllegalArgumentException.class, () -> new RoomAllocation("a", "small", 1, true, null, true));
        assertFalse(new RoomAllocation("a", "small", 1, true, "me", true).fields("listing").containsKey("movedInAt"));
    }
}
