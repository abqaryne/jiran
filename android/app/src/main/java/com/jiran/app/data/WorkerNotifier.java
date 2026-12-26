package com.jiran.app.data;

import java.util.HashMap;
import java.util.Map;

/**
 * E5.4: after a request, an answer or a message is saved, asks the Worker ({@code POST /notifications}) to tell the
 * other person. The server decides who and what from the stored data. The step itself is already saved, so a failure
 * here is ignored: the other person still sees it in Messages.
 */
final class WorkerNotifier {
    private static final WorkerApi.Callback<Boolean> IGNORED = new WorkerApi.Callback<Boolean>() {
        @Override
        public void success(Boolean value) { }

        @Override
        public void failure(WorkerApi.Problem problem) { }
    };

    private WorkerNotifier() { }

    static void listingRequest(String requestId) {
        send(body("listingRequest", requestId, null));
    }

    static void match(String matchId) {
        send(body("match", matchId, null));
    }

    static void message(String chatId, String messageId) {
        send(body("message", chatId, messageId));
    }

    static Map<String, Object> body(String source, String id, String messageId) {
        Map<String, Object> body = new HashMap<>();
        body.put("source", source);
        body.put("id", id);
        if (messageId != null) {
            body.put("messageId", messageId);
        }
        return body;
    }

    private static void send(Map<String, Object> body) {
        WorkerApi.post("/notifications", body, payload -> true, IGNORED);
    }
}
