package com.jiran.app.data;

import com.jiran.app.domain.notification.AppNotification;
import java.util.List;

/**
 * E5.4 client data layer for in-app {@code notifications} and per-user {@code fcmTokens}.
 * Notifications UI (Row 2) consumes {@link #listLatest}, {@link #observeLatest}, and {@link #markAsRead}.
 * Notification documents are created only by the server-side Worker.
 */
public interface NotificationsRepository {
    enum Problem { SIGN_IN_REQUIRED, NETWORK, DENIED, NOT_FOUND, INVALID }

    interface Callback<T> {
        void success(T value);
        void failure(Problem problem);
    }

    interface ListenerHandle {
        void remove();
    }

    void listLatest(int limit, Callback<List<AppNotification>> callback);

    ListenerHandle observeLatest(int limit, Callback<List<AppNotification>> callback);

    void markAsRead(String notificationId, Callback<Void> callback);

    void saveFcmToken(String token, Callback<Void> callback);

    void removeFcmToken(String token, Callback<Void> callback);

    void removeAllFcmTokens(Callback<Void> callback);
}
