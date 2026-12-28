package com.jiran.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.Collections;
import java.util.Map;
import org.junit.Test;

public final class WorkerHouseholdGatewayTest {
    @Test
    public void readsTheHouseholdAndTheNewCodeFromTheServerAnswer() {
        assertEquals("h1", WorkerHouseholdGateway.parseHouseholdId(Map.of("householdId", "h1", "joined", true)));
        assertEquals("K7M2QX", WorkerHouseholdGateway.parseInviteCode(Map.of("householdId", "h1", "inviteCode", "K7M2QX")));
    }

    @Test
    public void anAnswerWithoutTheFieldIsAnErrorNotASilentSuccess() {
        assertThrows(IllegalArgumentException.class, () -> WorkerHouseholdGateway.parseHouseholdId(Collections.emptyMap()));
        assertThrows(IllegalArgumentException.class, () -> WorkerHouseholdGateway.parseInviteCode(Map.of("inviteCode", "")));
        assertThrows(IllegalArgumentException.class, () -> WorkerHouseholdGateway.parseInviteCode(null));
    }
}
