package com.jiran.app.domain.notification;

/**
 * E5.4: One in-app notification item. Holds only a generic title/body, {@link NotificationType},
 * and {@code targetId} for deep-linking—never chat message text or private contact details.
 */
public final class AppNotification {
    public final String id;
    public final String recipientUid;
    public final String title;
    public final String body;
    public final NotificationType type;
    public final String targetId;
    public final boolean read;
    public final long createdAtMillis;

    public AppNotification(String id, String recipientUid, String title, String body, NotificationType type,
            String targetId, boolean read, long createdAtMillis) {
        if (isBlank(id) || isBlank(recipientUid) || isBlank(title) || isBlank(body)
                || type == null || isBlank(targetId)) {
            throw new IllegalArgumentException("Invalid notification");
        }
        this.id = id;
        this.recipientUid = recipientUid;
        this.title = title;
        this.body = body;
        this.type = type;
        this.targetId = targetId;
        this.read = read;
        this.createdAtMillis = createdAtMillis;
    }

    public AppNotification markRead() {
        return read ? this : new AppNotification(id, recipientUid, title, body, type, targetId, true, createdAtMillis);
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
