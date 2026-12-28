package com.jiran.app.domain.balance;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.Map;

/**
 * Formats integer sen into Ringgit display strings following {@code DESIGN.md} conventions
 * ({@code RM 1,500} for whole ringgit, {@code RM 33.34} when sen are non-zero).
 */
public final class MoneyFormat {

    private MoneyFormat() { }

    /** Formats a non-negative or signed amount in sen as {@code RM ...} (absolute value for negative). */
    public static String ringgit(long amountSen) {
        long abs = amountSen == Long.MIN_VALUE ? Long.MAX_VALUE : Math.abs(amountSen);
        long whole = abs / 100L;
        long sen = abs % 100L;
        NumberFormat nf = NumberFormat.getIntegerInstance(Locale.US);
        String prefix = amountSen < 0 ? "-RM " : "RM ";
        if (sen == 0L) {
            return prefix + nf.format(whole);
        }
        return String.format(Locale.US, "%s%s.%02d", prefix, nf.format(whole), sen);
    }

    /** Formats a member label so non-account occupants never expose personal data (FR5.1). */
    public static String memberLabel(String uid, String currentUid) {
        return memberLabel(uid, currentUid, null);
    }

    public static String memberLabel(String uid, String currentUid, Map<String, String> anonymousLabels) {
        if (uid == null || uid.trim().isEmpty()) {
            return "Occupant";
        }
        if (uid.equals(currentUid)) {
            return "You";
        }
        if (uid.startsWith("occupant_")) {
            String room = anonymousLabels == null ? null : anonymousLabels.get(uid);
            if (room == null) {
                room = uid.substring("occupant_".length());
                int roomIdSeparator = room.indexOf("__");
                if (roomIdSeparator >= 0) {
                    room = room.substring(0, roomIdSeparator);
                }
                room = room.replace('_', ' ').trim();
            }
            if (room.isEmpty()) {
                return "Occupant of the Master room";
            }
            String titled = Character.toUpperCase(room.charAt(0)) + room.substring(1).toLowerCase(Locale.US);
            return "Occupant of the " + titled + " room";
        }
        return "Housemate " + (uid.length() <= 4 ? uid : uid.substring(0, 4));
    }
}
