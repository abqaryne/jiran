package com.jiran.app.domain.chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public final class ViewingTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final long HOUR = 3_600_000L;

    private static ChatMessage proposal(String id, String sender, long at, String replyTo) {
        return new ChatMessage(id, sender, ChatMessage.Kind.VIEWING, "", null, at, replyTo, NOW - HOUR);
    }

    private static ChatMessage accept(String id, String sender, String proposal) {
        return new ChatMessage(id, sender, ChatMessage.Kind.VIEWING_ACCEPTED, "", null, null, proposal, NOW);
    }

    @Test public void proposalWaitsUntilTheOtherPersonAnswers() {
        ChatMessage p = proposal("p", "host", NOW + 24 * HOUR, null);
        List<ChatMessage> thread = Collections.singletonList(p);
        assertEquals(Viewing.Status.WAITING, Viewing.status(p, thread, NOW));
        assertTrue(Viewing.canAnswer(p, thread, "student", NOW));
        assertFalse("the proposer does not answer their own proposal", Viewing.canAnswer(p, thread, "host", NOW));
    }

    @Test public void confirmedOnlyByTheOtherPerson() {
        ChatMessage p = proposal("p", "host", NOW + 24 * HOUR, null);
        assertEquals(Viewing.Status.WAITING, Viewing.status(p, Arrays.asList(p, accept("a", "host", "p")), NOW));
        List<ChatMessage> thread = Arrays.asList(p, accept("a", "student", "p"));
        assertEquals(Viewing.Status.CONFIRMED, Viewing.status(p, thread, NOW));
        assertFalse(Viewing.canAnswer(p, thread, "student", NOW));
    }

    @Test public void anotherTimeChangesTheProposalAndWaitsItself() {
        ChatMessage first = proposal("p1", "host", NOW + 24 * HOUR, null);
        ChatMessage change = proposal("p2", "student", NOW + 48 * HOUR, "p1");
        List<ChatMessage> thread = Arrays.asList(first, change);
        assertEquals(Viewing.Status.CHANGED, Viewing.status(first, thread, NOW));
        assertEquals(Viewing.Status.WAITING, Viewing.status(change, thread, NOW));
        assertTrue(Viewing.canAnswer(change, thread, "host", NOW));
        assertFalse(Viewing.canAnswer(first, thread, "student", NOW));
    }

    @Test public void aTimeThatHasPassedCannotBeAnswered() {
        ChatMessage p = proposal("p", "host", NOW - 1, null);
        List<ChatMessage> thread = Collections.singletonList(p);
        assertEquals(Viewing.Status.PAST, Viewing.status(p, thread, NOW));
        assertFalse(Viewing.canAnswer(p, thread, "student", NOW));
    }

    @Test public void onlyLaterTimesAreAllowed() {
        assertFalse(Viewing.allowed(NOW - 1, NOW));
        assertFalse(Viewing.allowed(NOW, NOW));
        assertTrue(Viewing.allowed(NOW + 60_000L, NOW));
    }

    @Test public void pickedDayAndTimeAreReadInTheStudentsZone() {
        ZoneId kl = ZoneId.of("Asia/Kuala_Lumpur");
        long saturdayUtcMidnight = ZonedDateTime.of(2026, 12, 19, 0, 0, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli();
        long at = Viewing.at(saturdayUtcMidnight, 10, 0, kl);
        assertEquals(ZonedDateTime.of(2026, 12, 19, 10, 0, 0, 0, kl).toInstant().toEpochMilli(), at);
    }

    @Test public void firstDayIsTodayInTheStudentsZone() {
        ZoneId kl = ZoneId.of("Asia/Kuala_Lumpur");
        // 23:30 UTC on 18 Dec is already 19 Dec in Kuala Lumpur (UTC+8).
        long now = ZonedDateTime.of(2026, 12, 18, 23, 30, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli();
        long expected = ZonedDateTime.of(2026, 12, 19, 0, 0, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli();
        assertEquals(expected, Viewing.firstDay(now, kl));
    }

    @Test public void textLimitsMatchTheRules() {
        assertFalse(ChatText.valid(null));
        assertFalse(ChatText.valid("   "));
        assertTrue(ChatText.valid(" hi "));
        StringBuilder max = new StringBuilder();
        for (int i = 0; i < ChatText.MAX; i++) { max.append('x'); }
        assertTrue(ChatText.valid(max.toString()));
        assertFalse(ChatText.valid(max.append('x').toString()));
        assertEquals("hi", ChatDraft.text(" hi ").text);
    }

    @Test public void unknownKindsAreSkipped() {
        assertEquals(ChatMessage.Kind.VIEWING_ACCEPTED, ChatMessage.Kind.from("viewingAccepted"));
        assertEquals(null, ChatMessage.Kind.from("contract"));
    }
}
