package com.jiran.app.domain.notification;

/**
 * Notification categories supported by Jiran (E5.4, E7.5, E7.6).
 * Payloads carry only {@code type} and a target ID—never chat message bodies or phone numbers.
 */
public enum NotificationType {
    CONNECTION_REQUEST("connection_request"),
    REQUEST_ACCEPTED("request_accepted"),
    REQUEST_DECLINED("request_declined"),
    CHAT_MESSAGE("chat_message"),
    CHORE_REMINDER("chore_reminder"),
    RULE_CHANGE("rule_change");

    private final String stored;

    NotificationType(String stored) {
        this.stored = stored;
    }

    public String stored() {
        return stored;
    }

    public static NotificationType fromStored(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Notification type is required");
        }
        for (NotificationType type : values()) {
            if (type.stored.equals(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown notification type: " + value);
    }
}
