package com.jiran.app.ui.chat;

import android.content.ContentResolver;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.jiran.app.R;
import com.jiran.app.data.ChatPhotoGateway;
import com.jiran.app.data.ChatRepository;
import com.jiran.app.data.FirestoreChatRepository;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.data.GroupSource;
import com.jiran.app.data.ListingPhotoReader;
import com.jiran.app.data.RemotePhotoLoader;
import com.jiran.app.data.WorkerChatPhotoGateway;
import com.jiran.app.databinding.FragmentChatBinding;
import com.jiran.app.domain.chat.ChatMessage;
import com.jiran.app.domain.chat.ChatText;
import com.jiran.app.ui.auth.LauncherActivity;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.common.JiranSnackbar;
import com.jiran.app.ui.contract.ContractCheckEntry;
import java.time.ZoneId;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * E5.2 Chat (FR3.3): the thread of one Connection, live for both sides. The + button opens "Add to this chat";
 * a viewing proposal is confirmed or answered with another time. Read-only after the Connection ends.
 */
public class ChatFragment extends Fragment implements ChatAdapter.Actions {
    public static final String ARG_CHAT = "chatId";
    static final String ADD_RESULT = "chatAdd";
    static final String ADD_ACTION = "action";
    static final String ACTION_VIEWING = "viewing";
    static final String ACTION_PHOTO = "photo";
    static final String ACTION_CONTRACT = "contract";
    static final String ACTION_GROUP = "group";
    private static final ExecutorService PHOTOS = Executors.newSingleThreadExecutor();

    private FragmentChatBinding binding;
    private ChatViewModel model;
    private ChatAdapter adapter;
    private boolean leaving;
    private int shownRows = -1;

    private final ActivityResultLauncher<String[]> pickPhoto = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), this::photoPicked);

    public static Bundle args(String chatId) {
        Bundle args = new Bundle();
        args.putString(ARG_CHAT, chatId);
        return args;
    }

    protected void loadPhoto(String url, Consumer<Bitmap> done) {
        RemotePhotoLoader.INSTANCE.loadForCard(url, done);
    }

    protected ChatRepository createRepository() { return new FirestoreChatRepository(); }
    protected ChatPhotoGateway createPhotoGateway() { return new WorkerChatPhotoGateway(); }
    protected void closeScreen() { NavHostFragment.findNavController(this).popBackStack(); }
    /** E8.3: the private contract check. The other person never sees the file or the result. */
    protected void openContractCheck() {
        ContractCheckEntry.openUploadFromChat(NavHostFragment.findNavController(this));
    }
    /** "Form a group" opens the student's Group when there is one, because a student is in one Group at a time. */
    protected void openGroup() {
        GroupSource.repository().load(new GroupRepository.Callback<GroupRepository.Loaded>() {
            @Override public void success(GroupRepository.Loaded data) {
                if (binding == null) { return; }
                openGroupScreen(data.group == null ? R.id.groupCreateFragment : R.id.groupFragment);
            }
            @Override public void failure(GroupRepository.Problem problem) {
                if (binding == null) { return; }
                ChatFragment.this.notify(problem == GroupRepository.Problem.UNAVAILABLE ? R.string.group_unavailable
                        : R.string.group_error);
            }
        });
    }
    protected void openGroupScreen(int destination) { NavHostFragment.findNavController(this).navigate(destination); }

    ChatViewModel model() { return model; }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        String chatId = requireArguments().getString(ARG_CHAT, "");
        model = new ViewModelProvider(this, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new ChatViewModel(chatId, createRepository(), createPhotoGateway(), System::currentTimeMillis);
            }
        }).get(ChatViewModel.class);
        getChildFragmentManager().setFragmentResultListener(ADD_RESULT, this, (key, result) -> {
            String action = result.getString(ADD_ACTION, "");
            if (ACTION_VIEWING.equals(action)) {
                openViewing(null);
            } else if (ACTION_PHOTO.equals(action)) {
                pickPhoto.launch(new String[] {"image/jpeg", "image/png"});
            } else if (ACTION_CONTRACT.equals(action)) {
                openContractCheck();
            } else if (ACTION_GROUP.equals(action)) {
                openGroup();
            }
        });
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = FragmentChatBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        shownRows = -1;
        adapter = new ChatAdapter(model, this, ZoneId.systemDefault(), this::loadPhoto);
        LinearLayoutManager layout = new LinearLayoutManager(requireContext());
        layout.setStackFromEnd(true);
        binding.chatList.setLayoutManager(layout);
        binding.chatList.setAdapter(adapter);
        binding.chatBack.setOnClickListener(button -> closeScreen());
        binding.chatRetry.setOnClickListener(button -> model.reload());
        binding.chatAdd.setOnClickListener(button -> {
            if (model.canWrite() && getChildFragmentManager().findFragmentByTag("add") == null) {
                new ChatAddSheet().show(getChildFragmentManager(), "add");
            }
        });
        binding.chatSend.setOnClickListener(button -> {
            Editable text = binding.chatInput.getText();
            if (text != null && model.sendText(text.toString())) { text.clear(); }
        });
        binding.chatInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable text) { renderComposer(); }
        });
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            androidx.core.graphics.Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            target.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return insets;
        });
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
        ViewCompat.requestApplyInsets(view);
    }

    private void render() {
        if (binding == null || leaving) { return; }
        ChatViewModel.State state = model.state();
        if (state == ChatViewModel.State.AUTH) {
            leaving = true;
            startActivity(new Intent(requireContext(), LauncherActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            return;
        }
        ChatRepository.Chat chat = model.chat();
        binding.chatTitle.setText(chat == null || chat.name.isEmpty() ? getString(R.string.chat_title_fallback) : chat.name);
        int status = 0;
        InfoBannerView.Kind kind = InfoBannerView.Kind.INFO;
        if (state == ChatViewModel.State.LOADING) {
            status = R.string.chat_loading;
        } else if (state == ChatViewModel.State.ERROR) {
            status = R.string.chat_load_error;
            kind = InfoBannerView.Kind.WARNING;
        } else if (state == ChatViewModel.State.GONE) {
            status = R.string.chat_gone;
            kind = InfoBannerView.Kind.WARNING;
        } else if (model.sending()) {
            status = R.string.chat_sending;
        }
        binding.chatStatusBox.setVisibility(status == 0 ? View.GONE : View.VISIBLE);
        if (status != 0) {
            binding.chatStatus.setKind(kind);
            binding.chatStatus.setText(getString(status));
        }
        binding.chatRetry.setVisibility(state == ChatViewModel.State.ERROR ? View.VISIBLE : View.GONE);
        boolean ready = state == ChatViewModel.State.READY;
        binding.chatList.setVisibility(ready ? View.VISIBLE : View.INVISIBLE);
        binding.chatComposer.setVisibility(ready && chat != null && chat.active ? View.VISIBLE : View.GONE);
        if (ready) {
            adapter.show(true, model.messages());
            int rows = adapter.getItemCount();
            if (rows != shownRows) {
                binding.chatList.scrollToPosition(rows - 1);
                shownRows = rows;
            }
        }
        renderComposer();
        int notice = noticeText(model.takeNotice());
        if (notice != 0) { notify(notice); }
    }

    private void renderComposer() {
        if (binding == null) { return; }
        Editable text = binding.chatInput.getText();
        boolean write = model.canWrite();
        binding.chatSend.setEnabled(write && text != null && ChatText.valid(text.toString()));
        binding.chatAdd.setEnabled(write);
    }

    static int noticeText(ChatViewModel.Notice notice) {
        switch (notice) {
            case FAILED: return R.string.chat_failed;
            case PHOTO_UNAVAILABLE: return R.string.chat_photo_unavailable;
            case PHOTO_FAILED: return R.string.chat_photo_failed;
            case PAST_TIME: return R.string.chat_viewing_past_time;
            case CLOSED: return R.string.chat_closed;
            default: return 0;
        }
    }

    private void notify(int text) {
        if (binding != null) { JiranSnackbar.make(binding.getRoot(), getString(text)).show(); }
    }

    private void openViewing(String replyTo) {
        if (!model.canWrite() || getChildFragmentManager().findFragmentByTag("viewing") != null) { return; }
        ChatViewingSheet sheet = new ChatViewingSheet();
        sheet.setArguments(ChatViewingSheet.args(replyTo));
        sheet.show(getChildFragmentManager(), "viewing");
    }

    private void photoPicked(Uri uri) {
        if (uri == null || !model.canWrite()) { return; }
        ContentResolver resolver = requireContext().getApplicationContext().getContentResolver();
        ChatViewModel target = model;
        PHOTOS.execute(() -> {
            byte[] prepared;
            try {
                prepared = ListingPhotoReader.read(resolver, uri);
            } catch (Exception error) {
                prepared = null;
            }
            byte[] result = prepared;
            new Handler(Looper.getMainLooper()).post(() -> target.sendPhoto(result));
        });
    }

    @Override public void confirm(ChatMessage proposal) { model.confirm(proposal.id); }

    @Override public void suggest(ChatMessage proposal) { openViewing(proposal.id); }

    @Override public void openPhoto(ChatMessage photo) {
        Uri uri = Uri.parse(photo.attachmentUrl);
        if (!"https".equals(uri.getScheme())) { return; }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (android.content.ActivityNotFoundException error) {
            notify(R.string.chat_failed);
        }
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        adapter = null;
    }
}
