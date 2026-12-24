package com.jiran.app.data;

import com.jiran.app.domain.request.ConnectionRequest;
import java.util.HashMap;
import java.util.Map;

/** E5.1: live {@link ConnectionGateway} on {@code POST /connections} of the Worker. */
public final class WorkerConnectionGateway implements ConnectionGateway {
    @Override
    public void connect(ConnectionRequest request, Callback callback) {
        WorkerApi.post("/connections", body(request), WorkerConnectionGateway::chatId, new WorkerApi.Callback<String>() {
            @Override
            public void success(String chatId) {
                callback.connected(chatId);
            }

            @Override
            public void failure(WorkerApi.Problem problem) {
                if (problem == WorkerApi.Problem.NOT_CONFIGURED) {
                    callback.unavailable();
                } else {
                    callback.failed();
                }
            }
        });
    }

    /** The server reads who the two people are from the stored request, so only its ID is sent. */
    static Map<String, Object> body(ConnectionRequest request) {
        Map<String, Object> body = new HashMap<>();
        body.put("source", request.source == ConnectionRequest.Source.MATCH ? "match" : "listingRequest");
        body.put("id", request.id);
        return body;
    }

    /** One chat per Connection, with the same ID (schema: chats). */
    static String chatId(Object payload) {
        Object id = payload instanceof Map ? ((Map<?, ?>) payload).get("pairId") : null;
        if (!(id instanceof String) || ((String) id).isEmpty() || !"active".equals(((Map<?, ?>) payload).get("status"))) {
            throw new IllegalArgumentException("Invalid connection response");
        }
        return (String) id;
    }
}
