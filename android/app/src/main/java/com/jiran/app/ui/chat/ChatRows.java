package com.jiran.app.ui.chat;

import android.content.Context;
import android.view.View;
import com.jiran.app.R;
import com.jiran.app.databinding.ItemChatRowBinding;
import com.jiran.app.domain.chat.ChatSummary;
import com.jiran.app.ui.common.BadgeView;
import java.time.ZoneId;

/** A row of Messages · Chats (E5.2). */
public final class ChatRows {
    private ChatRows() { }

    public static void bind(Context context, ItemChatRowBinding row, ChatSummary chat, String me) {
        String title = ChatFormat.title(context, chat.name, chat.place);
        String last = ChatFormat.preview(context, chat, me, ZoneId.systemDefault());
        row.chatRowAvatar.setInitial(chat.name.isEmpty() ? "?" : chat.name);
        row.chatRowTitle.setText(title);
        row.chatRowLast.setText(last);
        row.chatRowBadge.setVisibility(chat.active ? View.GONE : View.VISIBLE);
        if (!chat.active) {
            row.chatRowBadge.setText(context.getString(R.string.chat_row_ended));
            row.chatRowBadge.setStatus(BadgeView.Status.NEUTRAL);
            row.chatRowBadge.setIcon(R.drawable.ic_history);
        }
        row.getRoot().setContentDescription(title + ". " + last + ". "
                + (chat.active ? "" : context.getString(R.string.chat_row_ended) + ". ")
                + context.getString(R.string.chat_row_open));
    }
}
