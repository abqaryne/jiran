package com.jiran.app.data;

import com.jiran.app.domain.request.ConnectionRequest;

/**
 * Asks the Worker to create {@code connections/{pairId}} after an accept (ADR-0007: only the Worker writes it).
 * The endpoint is Aaron's part of E5.1 and does not exist yet, so the app uses {@link Unavailable} until it lands.
 */
public interface ConnectionGateway {
    interface Callback {
        void connected(String chatId);
        void unavailable();
        void failed();
    }

    void connect(ConnectionRequest request, Callback callback);

    /** Until the Worker endpoint exists: the accept is saved, and the screen says the chat opens later. */
    final class Unavailable implements ConnectionGateway {
        @Override public void connect(ConnectionRequest request, Callback callback) { callback.unavailable(); }
    }
}
