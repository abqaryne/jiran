package com.jiran.app.domain.balance;

import java.util.Date;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Pure Java validation for 6-character Household invite codes (E7.2 Row 2, FR5.1).
 * Matches {@code backend/firestore.rules} ({@code ^[A-Z0-9]{6}$}) and 7-day validity from {@code createdAt}.
 */
public final class InviteCodePolicy {
    public static final long INVITE_TTL_MILLIS = 7L * 24L * 60L * 60L * 1000L;
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Z0-9]{6}$");

    private InviteCodePolicy() { }

    /** Trims and uppercases user-entered invite codes. Returns empty string for null input. */
    public static String normalize(String raw) {
        return raw == null ? "" : raw.trim().toUpperCase(Locale.US);
    }

    /** Returns true when {@code raw} normalizes to 6 uppercase ASCII letters/digits. */
    public static boolean isValidFormat(String raw) {
        return CODE_PATTERN.matcher(normalize(raw)).matches();
    }

    /** Returns true when an invite code created at {@code createdAt} is still valid at {@code nowMillis}. */
    public static boolean isActiveAt(Date createdAt, long nowMillis) {
        if (createdAt == null) {
            return false;
        }
        long ageMillis = nowMillis - createdAt.getTime();
        return ageMillis >= 0L && ageMillis < INVITE_TTL_MILLIS;
    }
}
