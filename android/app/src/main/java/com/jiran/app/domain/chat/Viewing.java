package com.jiran.app.domain.chat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

/**
 * FR3.3 viewing proposals in a chat. A proposal is confirmed by the other person, or changed by a new proposal
 * that points at it; the newest open proposal is the one to answer. Times are any day from today and any minute
 * (24-hour), never in the past.
 */
public final class Viewing {
    public enum Status { WAITING, CONFIRMED, CHANGED, PAST }

    private Viewing() { }

    public static Status status(ChatMessage proposal, List<ChatMessage> messages, long now) {
        if (proposal.kind != ChatMessage.Kind.VIEWING) { throw new IllegalArgumentException("not a proposal"); }
        boolean changed = false;
        for (ChatMessage message : messages) {
            if (!proposal.id.equals(message.replyTo)) { continue; }
            if (message.kind == ChatMessage.Kind.VIEWING_ACCEPTED && !message.sentBy(proposal.senderUid)) {
                return Status.CONFIRMED;
            }
            if (message.kind == ChatMessage.Kind.VIEWING) { changed = true; }
        }
        if (changed) { return Status.CHANGED; }
        return proposal.viewingAtMillis <= now ? Status.PAST : Status.WAITING;
    }

    /** Only the other person answers, and only while the proposal waits. */
    public static boolean canAnswer(ChatMessage proposal, List<ChatMessage> messages, String me, long now) {
        return !proposal.sentBy(me) && status(proposal, messages, now) == Status.WAITING;
    }

    /** A proposal must be later than now; the Rules check the same with the server clock. */
    public static boolean allowed(long atMillis, long now) { return atMillis > now; }

    /**
     * The picked day and time in the student's time zone. The date picker gives the day as UTC midnight
     * milliseconds, so the day is read in UTC and the time is placed in {@code zone}.
     */
    public static long at(long dayUtcMillis, int hour, int minute, ZoneId zone) {
        LocalDate day = Instant.ofEpochMilli(dayUtcMillis).atZone(ZoneOffset.UTC).toLocalDate();
        return day.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli();
    }

    /** Today in {@code zone}, as UTC midnight milliseconds: the first day the date picker allows. */
    public static long firstDay(long now, ZoneId zone) {
        LocalDate today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
        return today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
    }
}
