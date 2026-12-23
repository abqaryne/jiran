package com.jiran.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.jiran.app.domain.notification.AppNotification;
import com.jiran.app.domain.notification.NotificationType;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class NotificationDataTest {

    @Test
    public void notificationTypesRoundTripAllRequiredCategories() {
        String[] expected = {
            "connection_request",
            "request_accepted",
            "request_declined",
            "chat_message",
            "chore_reminder",
            "rule_change"
        };
        assertEquals(expected.length, NotificationType.values().length);
        for (String stored : expected) {
            NotificationType parsed = NotificationType.fromStored(stored);
            assertEquals(stored, parsed.stored());
        }
        assertThrows(IllegalArgumentException.class, () -> NotificationType.fromStored(null));
        assertThrows(IllegalArgumentException.class, () -> NotificationType.fromStored("unknown_type"));
    }

    @Test
    public void newRequestPayloadCarriesOnlyTypeAndTargetId() {
        Map<String, Object> payload = NotificationData.forNewRequest("notif1", "hostUid1", "listing1_student1");
        assertEquals("notif1", payload.get("notificationId"));
        assertEquals("hostUid1", payload.get("recipientUid"));
        assertEquals("connection_request", payload.get("type"));
        assertEquals(Boolean.FALSE, payload.get("read"));

        @SuppressWarnings("unchecked")
        Map<String, String> data = (Map<String, String>) payload.get("data");
        assertEquals(2, data.size());
        assertEquals("connection_request", data.get("type"));
        assertEquals("listing1_student1", data.get("targetId"));
    }

    @Test
    public void newChatMessagePayloadNeverContainsMessageBodyOrPhone() {
        Map<String, Object> payload = NotificationData.forNewChatMessage("notif2", "userB", "chat_123");
        assertEquals("chat_message", payload.get("type"));
        assertEquals("New message", payload.get("title"));
        assertEquals("You have a new chat message.", payload.get("body"));
        assertEquals(Boolean.FALSE, payload.get("read"));

        @SuppressWarnings("unchecked")
        Map<String, String> data = (Map<String, String>) payload.get("data");
        assertEquals(2, data.size());
        assertEquals("chat_message", data.get("type"));
        assertEquals("chat_123", data.get("targetId"));
    }

    @Test
    public void requestDecisionPayloadCoversAcceptedAndDeclined() {
        Map<String, Object> accepted = NotificationData.forRequestDecision("n3", "student1", "req1", true);
        assertEquals("request_accepted", accepted.get("type"));

        Map<String, Object> declined = NotificationData.forRequestDecision("n4", "student1", "req1", false);
        assertEquals("request_declined", declined.get("type"));
    }

    @Test
    public void buildPayloadRejectsPhoneNumbersInTitleOrBody() {
        assertThrows(IllegalArgumentException.class, () -> NotificationData.buildPayload(
                "n5", "uid1", NotificationType.CHAT_MESSAGE, "chat1",
                "Message from 012-3456789", "You have a message."));
        assertThrows(IllegalArgumentException.class, () -> NotificationData.buildPayload(
                "n6", "uid1", NotificationType.CONNECTION_REQUEST, "req1",
                "New request", "Call me at +60123456789"));
    }

    @Test
    public void appNotificationMarkReadUpdatesReadStateImmutably() {
        Map<String, String> data = new HashMap<>();
        data.put("type", "chore_reminder");
        data.put("targetId", "chore_7");

        AppNotification unread = NotificationData.fromFields(
                "n7", "uid1", "Chore due", "Kitchen cleaning is due today.",
                "chore_reminder", data, Boolean.FALSE, 1700000000000L);
        assertNotNull(unread);
        assertFalse(unread.read);
        assertEquals(NotificationType.CHORE_REMINDER, unread.type);
        assertEquals("chore_7", unread.targetId);

        AppNotification read = unread.markRead();
        assertTrue(read.read);
        assertFalse(unread.read);
        assertEquals(unread.id, read.id);
        assertEquals(unread.targetId, read.targetId);
    }

    @Test
    public void fromFieldsReturnsNullForMalformedDocuments() {
        assertNull(NotificationData.fromFields(
                "n8", "uid1", "Title", "Body", "rule_change", Collections.emptyMap(), Boolean.FALSE, 1L));
        assertNull(NotificationData.fromFields(
                "n8", "uid1", "Title", "Body", "bad_type",
                Collections.singletonMap("targetId", "hh1"), Boolean.FALSE, 1L));
    }

    @Test
    public void fcmTokenPayloadAndDocIdValidateAndHashCleanly() {
        String rawToken = "fcm_token_abc:123_xyz";
        Map<String, Object> tokenMap = NotificationData.fcmTokenPayload(rawToken);
        assertEquals(rawToken, tokenMap.get("token"));
        assertEquals("android", tokenMap.get("platform"));

        String docId = NotificationData.tokenDocId(rawToken);
        assertTrue(docId.matches("[A-Za-z0-9_.:-]{1,256}"));
        assertEquals(docId, NotificationData.tokenDocId(rawToken));

        assertThrows(IllegalArgumentException.class, () -> NotificationData.fcmTokenPayload("  "));
        assertThrows(IllegalArgumentException.class, () -> NotificationData.tokenDocId(null));
    }
}
