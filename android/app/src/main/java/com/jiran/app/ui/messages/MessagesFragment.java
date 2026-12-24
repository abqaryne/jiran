package com.jiran.app.ui.messages;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.core.widget.TextViewCompat;
import com.jiran.app.R;
import com.jiran.app.data.ChatRepository;
import com.jiran.app.data.ConnectionGateway;
import com.jiran.app.data.FirestoreChatRepository;
import com.jiran.app.data.FirestoreRequestsRepository;
import com.jiran.app.data.RequestsRepository;
import com.jiran.app.data.WorkerConnectionGateway;
import com.jiran.app.databinding.FragmentMessagesBinding;
import com.jiran.app.databinding.ItemChatRowBinding;
import com.jiran.app.databinding.ItemRequestReceivedBinding;
import com.jiran.app.databinding.ItemRequestSentBinding;
import com.jiran.app.domain.chat.ChatSummary;
import com.jiran.app.domain.request.ConnectionRequest;
import com.jiran.app.ui.auth.LauncherActivity;
import com.jiran.app.ui.chat.ChatFragment;
import com.jiran.app.ui.chat.ChatListViewModel;
import com.jiran.app.ui.chat.ChatRows;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.common.JiranSnackbar;
import com.jiran.app.ui.movein.MoveInCardFragment;
import java.util.List;

/**
 * E5.1 and E5.2 Messages: Chats (one per Connection, newest first) and Requests. Received requests are accepted or
 * declined here or in the detail.
 */
public class MessagesFragment extends Fragment {
    private static final String TAB = "tab";
    private FragmentMessagesBinding binding;
    private MessagesViewModel model;
    private ChatListViewModel chats;
    private boolean requestsTab;
    private boolean leaving;

    protected RequestsRepository createRepository() { return new FirestoreRequestsRepository(); }
    protected ConnectionGateway createGateway() { return new WorkerConnectionGateway(); }
    protected ChatRepository createChatRepository() { return new FirestoreChatRepository(); }
    protected void openChat(String chatId) {
        NavHostFragment.findNavController(this).navigate(R.id.chatFragment, ChatFragment.args(chatId));
    }
    protected MoveInCardFragment createMoveInCard() { return new MoveInCardFragment(); }
    protected void closeScreen() { NavHostFragment.findNavController(this).popBackStack(); }
    protected void openRequest(String id) {
        Bundle args = new Bundle();
        args.putString(RequestDetailFragment.ARG_ID, id);
        NavHostFragment.findNavController(this).navigate(R.id.requestDetailFragment, args);
    }

    /** Opens on the Requests tab or on Chats. */
    public static Bundle args(boolean requests) {
        Bundle args = new Bundle();
        args.putBoolean(TAB, requests);
        return args;
    }

    static MessagesViewModel viewModel(Fragment owner, RequestsRepository repository, ConnectionGateway gateway) {
        return new ViewModelProvider(owner.requireActivity(), new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new MessagesViewModel(repository, gateway, System::currentTimeMillis);
            }
        }).get(MessagesViewModel.class);
    }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        model = viewModel(this, createRepository(), createGateway());
        chats = new ViewModelProvider(this, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new ChatListViewModel(createChatRepository());
            }
        }).get(ChatListViewModel.class);
        Bundle from = state != null ? state : getArguments();
        requestsTab = from != null && from.getBoolean(TAB, false);
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = FragmentMessagesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        if (getChildFragmentManager().findFragmentById(R.id.messages_move_in) == null) {
            getChildFragmentManager().beginTransaction().add(R.id.messages_move_in, createMoveInCard()).commit();
        }
        binding.messagesBack.setOnClickListener(button -> closeScreen());
        binding.messagesTabChats.setOnClickListener(tab -> selectTab(false));
        binding.messagesTabRequests.setOnClickListener(tab -> selectTab(true));
        binding.messagesRetry.setOnClickListener(button -> {
            if (requestsTab) {
                model.reload();
            } else {
                chats.reload();
            }
        });
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            target.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
        chats.changes().observe(getViewLifecycleOwner(), ignored -> render());
        ViewCompat.requestApplyInsets(view);
    }

    @Override public void onStart() {
        super.onStart();
        if (model.state() != MessagesViewModel.State.LOADING && model.deciding() == null) { model.reload(); }
        if (chats.state() != ChatListViewModel.State.LOADING) { chats.reload(); }
    }

    private void selectTab(boolean requests) {
        requestsTab = requests;
        render();
    }

    private void render() {
        if (binding == null || leaving) { return; }
        MessagesViewModel.State state = model.state();
        if (state == MessagesViewModel.State.AUTH || chats.state() == ChatListViewModel.State.AUTH) {
            leaving = true;
            startActivity(new Intent(requireContext(), LauncherActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            return;
        }
        List<ConnectionRequest> received = model.received();
        binding.messagesTabRequests.setText(received.isEmpty() ? getString(R.string.messages_tab_requests)
                : getString(R.string.messages_tab_requests_count, received.size()));
        tabStyle(binding.messagesTabChats, !requestsTab);
        tabStyle(binding.messagesTabRequests, requestsTab);
        binding.messagesRequests.setVisibility(requestsTab && state == MessagesViewModel.State.READY ? View.VISIBLE : View.GONE);
        if (!requestsTab) {
            renderChats();
            return;
        }
        binding.messagesChatsEmpty.setVisibility(View.GONE);
        binding.messagesChats.setVisibility(View.GONE);
        renderStatus(state);
        if (state != MessagesViewModel.State.READY) { return; }
        binding.messagesReceived.removeAllViews();
        for (ConnectionRequest request : received) { addReceived(request); }
        if (received.isEmpty()) { emptyRow(binding.messagesReceived, R.string.messages_none_received); }
        binding.messagesSent.removeAllViews();
        List<ConnectionRequest> sent = model.sent();
        for (int i = 0; i < sent.size(); i++) { addSent(sent.get(i), i == sent.size() - 1); }
        if (sent.isEmpty()) { emptyRow(binding.messagesSent, R.string.messages_none_sent); }
    }

    private void renderChats() {
        ChatListViewModel.State state = chats.state();
        List<ChatSummary> list = chats.chats();
        boolean ready = state == ChatListViewModel.State.READY;
        int status = state == ChatListViewModel.State.LOADING ? R.string.chats_loading
                : state == ChatListViewModel.State.ERROR ? R.string.chats_load_error : 0;
        binding.messagesStatus.setVisibility(status == 0 ? View.GONE : View.VISIBLE);
        if (status != 0) {
            binding.messagesStatus.setKind(state == ChatListViewModel.State.ERROR
                    ? InfoBannerView.Kind.WARNING : InfoBannerView.Kind.INFO);
            binding.messagesStatus.setText(getString(status));
        }
        binding.messagesRetry.setVisibility(state == ChatListViewModel.State.ERROR ? View.VISIBLE : View.GONE);
        binding.messagesChatsEmpty.setVisibility(ready && list.isEmpty() ? View.VISIBLE : View.GONE);
        binding.messagesChats.setVisibility(ready ? View.VISIBLE : View.GONE);
        binding.messagesChats.removeAllViews();
        if (!ready) { return; }
        for (int i = 0; i < list.size(); i++) {
            ChatSummary chat = list.get(i);
            ItemChatRowBinding row = ItemChatRowBinding.inflate(getLayoutInflater(), binding.messagesChats, false);
            ChatRows.bind(requireContext(), row, chat, chats.me());
            if (i == list.size() - 1) { row.getRoot().setBackground(null); }
            row.getRoot().setOnClickListener(item -> openChat(chat.chatId));
            binding.messagesChats.addView(row.getRoot());
        }
    }

    private void renderStatus(MessagesViewModel.State state) {
        MessagesViewModel.Outcome outcome = model.takeOutcome();
        int message = 0;
        InfoBannerView.Kind kind = InfoBannerView.Kind.INFO;
        if (state == MessagesViewModel.State.LOADING) {
            message = R.string.messages_loading;
        } else if (state == MessagesViewModel.State.LOAD_ERROR) {
            message = R.string.messages_load_error;
            kind = InfoBannerView.Kind.WARNING;
        } else if (model.deciding() != null) {
            message = R.string.messages_deciding;
        }
        binding.messagesStatus.setVisibility(message == 0 ? View.GONE : View.VISIBLE);
        if (message != 0) {
            binding.messagesStatus.setKind(kind);
            binding.messagesStatus.setText(getString(message));
        }
        binding.messagesRetry.setVisibility(state == MessagesViewModel.State.LOAD_ERROR ? View.VISIBLE : View.GONE);
        String chatId = model.openChatId();
        if (outcome == MessagesViewModel.Outcome.ACCEPTED_CHAT_OPEN && chatId != null) {
            // Posted: this can run while the fragment manager is still coming back from the request detail.
            binding.getRoot().post(() -> {
                if (binding != null) { openChat(chatId); }
            });
            return;
        }
        int toast = outcomeMessage(outcome);
        if (toast != 0) { JiranSnackbar.make(binding.getRoot(), getString(toast)).show(); }
    }

    static int outcomeMessage(MessagesViewModel.Outcome outcome) {
        switch (outcome) {
            case ACCEPTED_CHAT_OPEN: return R.string.messages_accepted_open;
            case ACCEPTED_CHAT_LATER: return R.string.messages_accepted_later;
            case DECLINED: return R.string.messages_declined;
            case FAILED: return R.string.messages_failed;
            case CHANGED: return R.string.messages_changed;
            default: return 0;
        }
    }

    private void tabStyle(TextView tab, boolean selected) {
        tab.setSelected(selected);
        tab.setTextColor(ContextCompat.getColor(requireContext(),
                selected ? R.color.color_text_primary : R.color.color_text_secondary));
    }

    private void addReceived(ConnectionRequest request) {
        ItemRequestReceivedBinding item = ItemRequestReceivedBinding.inflate(getLayoutInflater(), binding.messagesReceived, false);
        item.requestAvatar.setInitial(request.initials);
        item.requestTitle.setText(RequestText.title(requireContext(), request));
        String facultyYear = RequestText.facultyYear(requireContext(), request);
        item.requestMeta.setText(facultyYear.isEmpty() ? "" : getString(R.string.request_meta_received, facultyYear));
        item.requestMessage.setText(getString(R.string.request_quote, request.message));
        boolean free = model.deciding() == null;
        item.requestAccept.setEnabled(free);
        item.requestDecline.setEnabled(free);
        item.requestAccept.setOnClickListener(button -> model.accept(request.id));
        item.requestDecline.setOnClickListener(button -> model.decline(request.id));
        item.requestOpen.setOnClickListener(row -> openRequest(request.id));
        binding.messagesReceived.addView(item.getRoot());
    }

    private void addSent(ConnectionRequest request, boolean last) {
        ItemRequestSentBinding item = ItemRequestSentBinding.inflate(getLayoutInflater(), binding.messagesSent, false);
        item.sentAvatar.setInitial(request.initials);
        item.sentTitle.setText(RequestText.title(requireContext(), request));
        String ago = RequestText.sentAgo(requireContext(), request, model.now());
        item.sentMeta.setText(request.place == null ? ago : getString(R.string.request_sent_meta, request.place, ago));
        RequestText.badge(item.sentBadge, request.status(model.now()));
        if (last) { item.getRoot().setBackground(null); }
        binding.messagesSent.addView(item.getRoot());
    }

    private void emptyRow(ViewGroup parent, int text) {
        TextView row = new TextView(requireContext());
        TextViewCompat.setTextAppearance(row, R.style.TextAppearance_Jiran_Meta);
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_12);
        row.setPadding(0, pad, 0, pad);
        row.setText(text);
        parent.addView(row);
    }

    @Override public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(TAB, requestsTab);
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
