package com.jiran.app.domain.rooms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public final class RoomDetailsTest {
    private static RoomDetails.Builder base() {
        RoomDetails.Builder b = new RoomDetails.Builder();
        b.roomId = "small";
        b.listingId = "listing";
        b.roomType = "small";
        b.priceSen = 45000;
        b.vacant = true;
        b.listingStatus = "active";
        b.unitRooms = Arrays.asList(
                new RoomDetails.UnitRoom("small", "small", 45000, true),
                new RoomDetails.UnitRoom("master", "master", 65000, false),
                new RoomDetails.UnitRoom("medium", "medium", 40000, true));
        return b;
    }

    @Test public void unitRowsListMasterMediumSmallAndMarkTheViewedRoom() {
        List<RoomDetails.UnitRow> rows = base().build().unitRows();
        assertEquals("master", rows.get(0).room.roomId);
        assertEquals("medium", rows.get(1).room.roomId);
        assertEquals("small", rows.get(2).room.roomId);
        assertTrue(rows.get(2).current);
        assertFalse(rows.get(0).current);
    }

    @Test public void onlyAnotherVacantRoomOpensItsDetails() {
        List<RoomDetails.UnitRow> rows = base().build().unitRows();
        assertFalse("occupied room has no chevron", rows.get(0).opensDetails);
        assertTrue("other vacant room opens", rows.get(1).opensDetails);
        assertFalse("viewed room does not open itself", rows.get(2).opensDetails);
    }

    @Test public void sameTypeRoomsAreOrderedByPrice() {
        RoomDetails.Builder b = base();
        b.unitRooms = Arrays.asList(new RoomDetails.UnitRoom("b", "small", 50000, true),
                new RoomDetails.UnitRoom("small", "small", 45000, true));
        List<RoomDetails.UnitRow> rows = b.build().unitRows();
        assertEquals("small", rows.get(0).room.roomId);
        assertEquals("b", rows.get(1).room.roomId);
    }

    @Test public void requestNeedsActiveListingVacantRoomAndAnotherHost() {
        assertTrue(base().build().canRequest());
        RoomDetails.Builder closed = base();
        closed.listingStatus = "closed";
        assertFalse(closed.build().canRequest());
        RoomDetails.Builder occupied = base();
        occupied.vacant = false;
        assertFalse(occupied.build().canRequest());
        RoomDetails.Builder own = base();
        own.viewerIsHost = true;
        assertFalse(own.build().canRequest());
        assertFalse("Host does not report their own listing", own.build().canReport());
    }

    @Test public void withSavedKeepsEverythingElse() {
        RoomDetails details = base().build();
        RoomDetails saved = details.withSaved(true);
        assertTrue(saved.saved);
        assertFalse(details.saved);
        assertEquals(details.priceSen, saved.priceSen);
        assertEquals(details.unitRooms.size(), saved.unitRooms.size());
    }

    @Test public void reportNoteIsTrimmedBlankIsNullAndLongIsRefused() {
        assertEquals("Asked for money", ReportReason.cleanNote("  Asked for money  "));
        assertEquals(null, ReportReason.cleanNote("   "));
        assertEquals(null, ReportReason.cleanNote(null));
        String max = new String(new char[ReportReason.NOTE_MAX]).replace('\0', 'x');
        assertEquals(max, ReportReason.cleanNote(max));
        try {
            ReportReason.cleanNote(max + "x");
            throw new AssertionError("expected a refusal");
        } catch (IllegalArgumentException expected) {
            assertTrue(true);
        }
    }

    @Test public void storedReasonsMatchTheRules() {
        assertEquals("not_real", ReportReason.NOT_REAL.stored);
        assertEquals("money_before_viewing", ReportReason.MONEY_BEFORE_VIEWING.stored);
        assertEquals("not_a_room", ReportReason.NOT_A_ROOM.stored);
        assertEquals("other", ReportReason.OTHER.stored);
    }
}
