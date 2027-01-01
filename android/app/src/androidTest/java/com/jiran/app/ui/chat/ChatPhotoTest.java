package com.jiran.app.ui.chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.FrameLayout;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.jiran.app.R;
import com.jiran.app.data.ChatPhotoGateway;
import com.jiran.app.data.ChatRepository;
import com.jiran.app.databinding.ItemChatPhotoBinding;
import com.jiran.app.domain.chat.ChatDraft;
import com.jiran.app.domain.chat.ChatMessage;
import com.jiran.app.domain.chat.ChatSummary;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class ChatPhotoTest {
    @Test public void recycledBubbleShowsAndOpensOnlyItsCurrentPhoto() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = new ContextThemeWrapper(
                    InstrumentationRegistry.getInstrumentation().getTargetContext(), R.style.Theme_Jiran);
            ChatViewModel model = new ChatViewModel("chat", new ThreadStub(), new ChatPhotoGateway.Unavailable(),
                    System::currentTimeMillis);
            List<Consumer<Bitmap>> pending = new ArrayList<>();
            List<String> requested = new ArrayList<>();
            List<ChatMessage> opened = new ArrayList<>();
            ChatAdapter adapter = new ChatAdapter(model, new ChatAdapter.Actions() {
                @Override public void confirm(ChatMessage proposal) { }
                @Override public void suggest(ChatMessage proposal) { }
                @Override public void openPhoto(ChatMessage photo) { opened.add(photo); }
            }, ZoneId.systemDefault(), (url, done) -> {
                requested.add(url);
                pending.add(done);
            });
            ChatMessage mine = photo("me", "first");
            ChatMessage other = photo("other", "third");
            adapter.show(false, Arrays.asList(mine, photo("me", "second"), other));
            ChatAdapter.Holder holder = adapter.createViewHolder(new FrameLayout(context), adapter.getItemViewType(0));
            ItemChatPhotoBinding item = ItemChatPhotoBinding.bind(holder.itemView);
            Bitmap picture = Bitmap.createBitmap(50, 50, Bitmap.Config.ARGB_8888);

            adapter.bindViewHolder(holder, 0);
            pending.get(0).accept(picture);
            assertNotNull(item.chatPhotoImage.getDrawable());
            assertEquals(View.VISIBLE, item.chatPhotoImage.getVisibility());
            assertEquals(View.GONE, item.chatPhotoBubble.getVisibility());
            assertEquals(context.getString(R.string.chat_photo_mine), item.chatPhotoImage.getContentDescription());
            item.chatPhotoImage.performClick();
            assertSame(mine, opened.get(0));

            adapter.bindViewHolder(holder, 1);
            assertNull(item.chatPhotoImage.getDrawable());
            adapter.bindViewHolder(holder, 2);
            assertEquals(Arrays.asList("first", "second", "third"), requested);
            pending.get(1).accept(picture);
            assertNull(item.chatPhotoImage.getDrawable());
            pending.get(2).accept(null);
            assertEquals(View.GONE, item.chatPhotoImage.getVisibility());
            assertEquals(View.VISIBLE, item.chatPhotoBubble.getVisibility());
            assertEquals(context.getString(R.string.chat_photo_from, "Sample"), item.chatPhotoBubble.getContentDescription());
            item.chatPhotoBubble.performClick();
            assertSame(other, opened.get(1));
        });
    }

    private static ChatMessage photo(String sender, String url) {
        return new ChatMessage(url, sender, ChatMessage.Kind.PHOTO, null, url, null, null, 1L);
    }

    private static final class ThreadStub implements ChatRepository {
        @Override public String me() { return "me"; }
        @Override public void open(String id, Callback<Chat> callback) {
            callback.success(new Chat(id, "other", "Sample", null, true));
        }
        @Override public Registration listen(String id, Listener listener) { return () -> { }; }
        @Override public void chats(Callback<List<ChatSummary>> callback) { }
        @Override public void send(String id, ChatDraft draft, Callback<Void> callback) { }
    }
}
