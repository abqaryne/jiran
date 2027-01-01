package com.jiran.app.ui.chat;

import android.graphics.Bitmap;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.jiran.app.R;
import com.jiran.app.databinding.ItemChatBannerBinding;
import com.jiran.app.databinding.ItemChatNoteBinding;
import com.jiran.app.databinding.ItemChatPhotoBinding;
import com.jiran.app.databinding.ItemChatTextBinding;
import com.jiran.app.databinding.ItemChatViewingBinding;
import com.jiran.app.domain.chat.ChatMessage;
import com.jiran.app.domain.chat.Viewing;
import com.jiran.app.ui.common.BadgeView;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.common.PhotoPreview;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** The thread: the Connection banner first, then each message in the order the server gives. */
final class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.Holder> {
    interface Actions {
        void confirm(ChatMessage proposal);
        void suggest(ChatMessage proposal);
        void openPhoto(ChatMessage photo);
    }

    private static final int BANNER = 0;
    private static final int TEXT = 1;
    private static final int PHOTO = 2;
    private static final int VIEWING = 3;
    private static final int NOTE = 4;
    private static final int EMPTY = 5;

    private final ChatViewModel model;
    private final Actions actions;
    private final ZoneId zone;
    private final BiConsumer<String, Consumer<Bitmap>> photos;
    private final List<ChatMessage> rows = new ArrayList<>();
    private boolean banner;
    private boolean empty;

    ChatAdapter(ChatViewModel model, Actions actions, ZoneId zone, BiConsumer<String, Consumer<Bitmap>> photos) {
        this.photos = photos;
        this.model = model;
        this.actions = actions;
        this.zone = zone;
    }

    @SuppressWarnings("NotifyDataSetChanged")
    void show(boolean showBanner, List<ChatMessage> messages) {
        banner = showBanner;
        rows.clear();
        rows.addAll(messages);
        empty = showBanner && messages.isEmpty();
        notifyDataSetChanged();
    }

    private int offset() { return banner ? 1 : 0; }

    @Override public int getItemCount() { return offset() + rows.size() + (empty ? 1 : 0); }

    @Override public int getItemViewType(int position) {
        if (banner && position == 0) { return BANNER; }
        if (empty) { return EMPTY; }
        switch (rows.get(position - offset()).kind) {
            case PHOTO: return PHOTO;
            case VIEWING: return VIEWING;
            case VIEWING_ACCEPTED: return NOTE;
            default: return TEXT;
        }
    }

    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        switch (type) {
            case BANNER: return new Holder(ItemChatBannerBinding.inflate(inflater, parent, false).getRoot());
            case PHOTO: return new Holder(ItemChatPhotoBinding.inflate(inflater, parent, false).getRoot());
            case VIEWING: return new Holder(ItemChatViewingBinding.inflate(inflater, parent, false).getRoot());
            case NOTE: case EMPTY: return new Holder(ItemChatNoteBinding.inflate(inflater, parent, false).getRoot());
            default: return new Holder(ItemChatTextBinding.inflate(inflater, parent, false).getRoot());
        }
    }

    @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
        View view = holder.itemView;
        switch (getItemViewType(position)) {
            case BANNER:
                bindBanner(ItemChatBannerBinding.bind(view));
                return;
            case EMPTY:
                ItemChatNoteBinding.bind(view).chatNote.setText(R.string.chat_empty);
                return;
            default: break;
        }
        ChatMessage message = rows.get(position - offset());
        switch (getItemViewType(position)) {
            case PHOTO:
                bindPhoto(ItemChatPhotoBinding.bind(view), message);
                break;
            case VIEWING:
                bindViewing(ItemChatViewingBinding.bind(view), message);
                break;
            case NOTE:
                bindNote(ItemChatNoteBinding.bind(view), message);
                break;
            default:
                bindText(ItemChatTextBinding.bind(view), message);
                break;
        }
    }

    private String name() { return model.chat() == null ? "" : model.chat().name; }

    private void bindBanner(ItemChatBannerBinding item) {
        boolean active = model.chat() != null && model.chat().active;
        item.chatBanner.setKind(active ? InfoBannerView.Kind.SUCCESS : InfoBannerView.Kind.WARNING);
        item.chatBanner.setText(item.getRoot().getContext().getString(active ? R.string.chat_connected : R.string.chat_ended));
    }

    private void bindText(ItemChatTextBinding item, ChatMessage message) {
        boolean mine = message.sentBy(model.me());
        item.chatTextRow.setGravity(mine ? Gravity.END : Gravity.START);
        item.chatTextBubble.setText(message.text);
        item.chatTextBubble.setBackgroundResource(mine ? R.drawable.bg_chat_mine : R.drawable.bg_chat_theirs);
        item.chatTextBubble.setTextColor(ContextCompat.getColor(item.getRoot().getContext(),
                mine ? R.color.color_text_on_brand : R.color.color_text_primary));
        item.chatTextBubble.setContentDescription(mine
                ? item.getRoot().getContext().getString(R.string.chat_mine_label, message.text)
                : item.getRoot().getContext().getString(R.string.chat_theirs_label, name(), message.text));
        item.chatTextMeta.setVisibility(message.pending() ? View.VISIBLE : View.GONE);
    }

    private void bindPhoto(ItemChatPhotoBinding item, ChatMessage message) {
        boolean mine = message.sentBy(model.me());
        item.chatPhotoRow.setGravity(mine ? Gravity.END : Gravity.START);
        item.chatPhotoBubble.setContentDescription(mine
                ? item.getRoot().getContext().getString(R.string.chat_photo_mine)
                : item.getRoot().getContext().getString(R.string.chat_photo_from, name()));
        item.chatPhotoImage.setContentDescription(item.chatPhotoBubble.getContentDescription());
        View.OnClickListener open = button -> actions.openPhoto(message);
        item.chatPhotoBubble.setOnClickListener(open);
        item.chatPhotoImage.setOnClickListener(open);
        PhotoPreview.bind(item.chatPhotoImage, item.chatPhotoBubble, message.attachmentUrl, photos);
    }

    private void bindViewing(ItemChatViewingBinding item, ChatMessage proposal) {
        android.content.Context context = item.getRoot().getContext();
        item.chatViewingTitle.setText(context.getString(R.string.chat_viewing_title,
                ChatFormat.when(proposal.viewingAtMillis, zone)));
        String place = model.chat() == null ? null : model.chat().place;
        item.chatViewingPlace.setVisibility(place == null ? View.GONE : View.VISIBLE);
        item.chatViewingPlace.setText(place);
        boolean mine = proposal.sentBy(model.me());
        item.chatViewingBy.setText(mine ? context.getString(R.string.chat_viewing_by_you)
                : context.getString(R.string.chat_viewing_by_them, name()));
        boolean answer = model.canAnswer(proposal);
        item.chatViewingActions.setVisibility(answer ? View.VISIBLE : View.GONE);
        item.chatViewingBadge.setVisibility(answer ? View.GONE : View.VISIBLE);
        boolean free = !model.sending();
        item.chatViewingConfirm.setEnabled(free);
        item.chatViewingSuggest.setEnabled(free);
        item.chatViewingConfirm.setOnClickListener(button -> actions.confirm(proposal));
        item.chatViewingSuggest.setOnClickListener(button -> actions.suggest(proposal));
        if (!answer) { badge(item.chatViewingBadge, model.status(proposal), context); }
    }

    private void badge(BadgeView badge, Viewing.Status status, android.content.Context context) {
        switch (status) {
            case CONFIRMED:
                badge.setText(context.getString(R.string.chat_viewing_confirmed));
                badge.setStatus(BadgeView.Status.SUCCESS);
                badge.setIcon(R.drawable.ic_check);
                break;
            case CHANGED:
                badge.setText(context.getString(R.string.chat_viewing_changed));
                badge.setStatus(BadgeView.Status.NEUTRAL);
                badge.setIcon(R.drawable.ic_swap_horiz);
                break;
            case PAST:
                badge.setText(context.getString(R.string.chat_viewing_past));
                badge.setStatus(BadgeView.Status.NEUTRAL);
                badge.setIcon(R.drawable.ic_history);
                break;
            default:
                badge.setText(context.getString(R.string.chat_viewing_waiting, name()));
                badge.setStatus(BadgeView.Status.BRAND);
                badge.setIcon(R.drawable.ic_schedule);
                break;
        }
    }

    private void bindNote(ItemChatNoteBinding item, ChatMessage accept) {
        android.content.Context context = item.getRoot().getContext();
        item.chatNote.setText(accept.sentBy(model.me()) ? context.getString(R.string.chat_confirmed_you)
                : context.getString(R.string.chat_confirmed_them, name()));
    }

    static final class Holder extends RecyclerView.ViewHolder {
        Holder(View view) { super(view); }
    }
}
