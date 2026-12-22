package com.jiran.app.domain.balance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Date;
import org.junit.Test;

public class InviteCodePolicyTest {

    @Test
    public void normalizeAndValidateSixCharacterCode() {
        assertEquals("AB12CD", InviteCodePolicy.normalize("  ab12cd "));
        assertEquals("", InviteCodePolicy.normalize(null));

        assertTrue(InviteCodePolicy.isValidFormat("AB12CD"));
        assertTrue(InviteCodePolicy.isValidFormat("a1b2c3"));
        assertFalse(InviteCodePolicy.isValidFormat(null));
        assertFalse(InviteCodePolicy.isValidFormat("AB12C"));
        assertFalse(InviteCodePolicy.isValidFormat("AB12CD7"));
        assertFalse(InviteCodePolicy.isValidFormat("AB12C!"));
    }

    @Test
    public void sevenDayExpiryBoundary() {
        long createdMs = 1_700_000_000_000L;
        Date createdAt = new Date(createdMs);
        assertTrue(InviteCodePolicy.isActiveAt(createdAt, createdMs));
        assertTrue(InviteCodePolicy.isActiveAt(createdAt, createdMs + InviteCodePolicy.INVITE_TTL_MILLIS - 1L));
        assertFalse(InviteCodePolicy.isActiveAt(createdAt, createdMs + InviteCodePolicy.INVITE_TTL_MILLIS));
        assertFalse(InviteCodePolicy.isActiveAt(createdAt, createdMs - 1L));
        assertFalse(InviteCodePolicy.isActiveAt(null, createdMs));
    }
}
