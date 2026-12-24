package com.jiran.app.ui.gallery;

import com.jiran.app.data.NotificationsRepository;
import com.jiran.app.domain.notification.AppNotification;
import com.jiran.app.domain.notification.NotificationType;
import java.util.ArrayList;
import java.util.List;

/** Fictional notifications of every type for the sample app. Read states stay in memory. */
final class SampleNotificationsRepository implements NotificationsRepository {
    static final SampleNotificationsRepository INSTANCE = new SampleNotificationsRepository();
    private static final long HOUR = 60L * 60 * 1000;
    private final List<AppNotification> items = new ArrayList<>();

    private SampleNotificationsRepository() { reset(); }

    void reset() {
        items.clear();
        add("request", "New connection request", "Someone sent you a connection request.",
                NotificationType.CONNECTION_REQUEST, "sample-match-hz", false, 0);
        add("message", "New message", "You have a new chat message.", NotificationType.CHAT_MESSAGE, "sample-host",
                false, 0);
        add("accepted", "Request accepted", "Your connection request was accepted.",
                NotificationType.REQUEST_ACCEPTED, "sample-match", true, 26);
        add("chore", "Your turn: take out the rubbish", "Due yesterday", NotificationType.CHORE_REMINDER,
                "sample-chore", true, 30);
        add("rule", "New house rule to accept", "Open House rules to read it.", NotificationType.RULE_CHANGE,
                "sample-rule", true, 50);
        add("declined", "Request declined", "Your connection request was declined.",
                NotificationType.REQUEST_DECLINED, "sample-sent-hz", true, 72);
    }

    private void add(String id, String title, String body, NotificationType type, String target, boolean read,
            int hoursAgo) {
        items.add(new AppNotification("sample-" + id, SampleChatRepository.ME, title, body, type, target, read,
                System.currentTimeMillis() - hoursAgo * HOUR));
    }

    @Override public void listLatest(int limit, Callback<List<AppNotification>> callback) {
        callback.success(new ArrayList<>(items));
    }

    @Override public ListenerHandle observeLatest(int limit, Callback<List<AppNotification>> callback) {
        listLatest(limit, callback);
        return () -> { };
    }

    @Override public void markAsRead(String notificationId, Callback<Void> callback) {
        items.replaceAll(item -> item.id.equals(notificationId) ? item.markRead() : item);
        callback.success(null);
    }

    @Override public void saveFcmToken(String token, Callback<Void> callback) { callback.success(null); }

    @Override public void removeFcmToken(String token, Callback<Void> callback) { callback.success(null); }

    @Override public void removeAllFcmTokens(Callback<Void> callback) { callback.success(null); }
}
