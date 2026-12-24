package com.jiran.app.ui.notifications;

import android.os.Bundle;
import com.jiran.app.R;
import com.jiran.app.domain.notification.AppNotification;
import com.jiran.app.domain.notification.NotificationType;
import com.jiran.app.ui.chat.ChatFragment;
import com.jiran.app.ui.messages.MessagesFragment;
import com.jiran.app.ui.unit.UnitFragment;

/** E5.4: which screen a notification opens, and its icon. A notification carries only a type and an ID. */
final class NotificationTarget {
    private NotificationTarget() { }

    static int destination(NotificationType type) {
        switch (type) {
            case CHAT_MESSAGE: return R.id.chatFragment;
            case CHORE_REMINDER:
            case RULE_CHANGE: return R.id.unitFragment;
            default: return R.id.messagesFragment;
        }
    }

    /** Requests open the Requests tab, not one request: it may be cancelled or expired by now. */
    static Bundle arguments(AppNotification item) {
        switch (item.type) {
            case CHAT_MESSAGE: return ChatFragment.args(item.targetId);
            case CHORE_REMINDER: return UnitFragment.args(UnitFragment.TAB_CHORES);
            case RULE_CHANGE: return UnitFragment.args(UnitFragment.TAB_RULES);
            default: return MessagesFragment.args(item.type != NotificationType.REQUEST_ACCEPTED);
        }
    }

    static int icon(NotificationType type) {
        switch (type) {
            case CONNECTION_REQUEST: return R.drawable.ic_mark_email_unread;
            case REQUEST_ACCEPTED: return R.drawable.ic_check_circle;
            case REQUEST_DECLINED: return R.drawable.ic_close;
            case CHAT_MESSAGE: return R.drawable.ic_chat_bubble;
            case CHORE_REMINDER: return R.drawable.ic_cleaning_services;
            default: return R.drawable.ic_gavel;
        }
    }
}
