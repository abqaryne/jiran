package com.jiran.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.jiran.app.domain.request.ConnectionRequest;
import java.util.Collections;
import java.util.Map;
import org.junit.Test;

public final class WorkerConnectionGatewayTest {
    private static ConnectionRequest request(ConnectionRequest.Source source, String id) {
        return new ConnectionRequest(id, source, ConnectionRequest.Direction.RECEIVED, "student", "S.A.", "", 0,
                Collections.emptyList(), null, null, null, "Hello", ConnectionRequest.Status.PENDING, 0L);
    }

    @Test
    public void sendsOnlyTheSourceAndTheRequestId() {
        assertEquals(Map.of("source", "listingRequest", "id", "l1_student"),
                WorkerConnectionGateway.body(request(ConnectionRequest.Source.LISTING, "l1_student")));
        assertEquals(Map.of("source", "match", "id", "amy_ben"),
                WorkerConnectionGateway.body(request(ConnectionRequest.Source.MATCH, "amy_ben")));
    }

    @Test
    public void theChatIdIsThePairOfAnActiveConnection() {
        assertEquals("host_student", WorkerConnectionGateway.chatId(Map.of("pairId", "host_student", "status", "active")));
        assertThrows(IllegalArgumentException.class,
                () -> WorkerConnectionGateway.chatId(Map.of("pairId", "host_student", "status", "ended")));
        assertThrows(IllegalArgumentException.class, () -> WorkerConnectionGateway.chatId(Map.of("status", "active")));
        assertThrows(IllegalArgumentException.class, () -> WorkerConnectionGateway.chatId(null));
    }
}
