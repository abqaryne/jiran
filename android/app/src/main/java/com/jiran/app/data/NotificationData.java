package com.jiran.app.data;

import com.jiran.app.domain.notification.AppNotification;
import com.jiran.app.domain.notification.NotificationType;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Pure payload mapping and sanitization for {@code notifications} and {@code users/{uid}/fcmTokens} (E5.4).
 * Ensures notification payloads carry only {@code type} and {@code targetId}—never chat message bodies,
 * phone numbers, or other private contact details.
 */
public final class NotificationData {
    private static final int MAX_ID_LENGTH = 128;
    private static final int MAX_TOKEN_LENGTH = 4096;
    private static final Pattern ID_PATTERN = Pattern.compile("[A-Za-z0-9_-]{1,128}");
    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "(?:\\+?60|0)[1-9](?:[-.\\s]?\\d){7,10}|\\b\\d{3}[-.\\s]?\\d{3,4}[-.\\s]?\\d{4}\\b");

    private NotificationData() {
    }

    public static void validateId(String value, String label) {
        if (value == null || !ID_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid " + label);
        }
    }

    /** Builds a sanitized notification payload for a new Connection request (no message text or phone). */
    public static Map<String, Object> forNewRequest(String notificationId, String recipientUid, String requestId) {
        return buildPayload(notificationId, recipientUid, NotificationType.CONNECTION_REQUEST, requestId,
                "New connection request", "Someone sent you a connection request.");
    }

    /** Builds a sanitized notification payload for an accepted or declined Connection request. */
    public static Map<String, Object> forRequestDecision(String notificationId, String recipientUid, String requestId,
            boolean accepted) {
        NotificationType type = accepted ? NotificationType.REQUEST_ACCEPTED : NotificationType.REQUEST_DECLINED;
        String title = accepted ? "Request accepted" : "Request declined";
        String body = accepted ? "Your connection request was accepted." : "Your connection request was declined.";
        return buildPayload(notificationId, recipientUid, type, requestId, title, body);
    }

    /** Builds a sanitized notification payload for a new chat message (no message body or phone). */
    public static Map<String, Object> forNewChatMessage(String notificationId, String recipientUid, String chatId) {
        return buildPayload(notificationId, recipientUid, NotificationType.CHAT_MESSAGE, chatId,
                "New message", "You have a new chat message.");
    }

    /** Builds a sanitized notification document map; {@code data} contains only {@code type} and {@code targetId}. */
    public static Map<String, Object> buildPayload(String notificationId, String recipientUid, NotificationType type,
            String targetId, String title, String body) {
        validateId(notificationId, "notificationId");
        validateId(recipientUid, "recipientUid");
        validateId(targetId, "targetId");
        if (type == null) {
            throw new IllegalArgumentException("NotificationType is required");
        }
        String cleanTitle = requireSafeText(title, "title", 100);
        String cleanBody = requireSafeText(body, "body", 200);

        Map<String, String> data = new HashMap<>();
        data.put("type", type.stored());
        data.put("targetId", targetId);

        Map<String, Object> payload = new HashMap<>();
        payload.put("notificationId", notificationId);
        payload.put("recipientUid", recipientUid);
        payload.put("title", cleanTitle);
        payload.put("body", cleanBody);
        payload.put("type", type.stored());
        payload.put("data", Collections.unmodifiableMap(data));
        payload.put("read", Boolean.FALSE);
        return payload;
    }

    /** Builds the Firestore map for {@code users/{uid}/fcmTokens/{tokenId}} (excluding server {@code updatedAt}). */
    public static Map<String, Object> fcmTokenPayload(String token) {
        if (token == null || token.trim().isEmpty() || token.length() > MAX_TOKEN_LENGTH) {
            throw new IllegalArgumentException("Invalid FCM token");
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("token", token.trim());
        payload.put("platform", "android");
        return payload;
    }

    /** Deterministic Firestore document ID for an FCM token (SHA-256 hex digest). */
    public static String tokenDocId(String token) {
        if (token == null || token.trim().isEmpty() || token.length() > MAX_TOKEN_LENGTH) {
            throw new IllegalArgumentException("Invalid FCM token");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.trim().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16));
                hex.append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 unavailable", error);
        }
    }

    /** Parses raw Firestore fields into an {@link AppNotification}, returning null if malformed. */
    public static AppNotification fromFields(String id, String recipientUid, String title, String body,
            String typeRaw, Map<?, ?> dataMap, Boolean read, long createdAtMillis) {
        if (id == null || id.length() > MAX_ID_LENGTH || dataMap == null) {
            return null;
        }
        Object targetObj = dataMap.get("targetId");
        if (!(targetObj instanceof String)) {
            return null;
        }
        try {
            return new AppNotification(id, recipientUid, title, body, NotificationType.fromStored(typeRaw),
                    (String) targetObj, Boolean.TRUE.equals(read), createdAtMillis);
        } catch (IllegalArgumentException error) {
            return null;
        }
    }

    private static String requireSafeText(String value, String label, int maxLen) {
        if (value == null) {
            throw new IllegalArgumentException("Missing " + label);
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty() || trimmed.length() > maxLen) {
            throw new IllegalArgumentException("Invalid " + label + " length");
        }
        if (PHONE_PATTERN.matcher(trimmed).find()) {
            throw new IllegalArgumentException("Notification " + label + " must not contain phone numbers");
        }
        return trimmed;
    }
}
