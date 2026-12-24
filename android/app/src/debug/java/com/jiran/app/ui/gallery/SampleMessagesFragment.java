package com.jiran.app.ui.gallery;

import android.os.Bundle;
import com.jiran.app.data.ChatRepository;
import com.jiran.app.data.ConnectionGateway;
import com.jiran.app.data.RequestsRepository;
import com.jiran.app.ui.chat.ChatFragment;
import com.jiran.app.ui.messages.MessagesFragment;
import com.jiran.app.ui.messages.RequestDetailFragment;
import com.jiran.app.ui.movein.MoveInCardFragment;

/** Messages with fictional chats and requests; no Firebase calls. Accept shows the "chat opens later" state. */
public final class SampleMessagesFragment extends MessagesFragment {
    @Override protected RequestsRepository createRepository() { return SampleRequestsRepository.INSTANCE; }
    @Override protected ConnectionGateway createGateway() { return new ConnectionGateway.Unavailable(); }
    @Override protected ChatRepository createChatRepository() { return SampleChatRepository.INSTANCE; }
    @Override protected MoveInCardFragment createMoveInCard() { return new SampleMoveInCardFragment(); }
    @Override protected void closeScreen() { requireActivity().finish(); }
    @Override protected void openChat(String chatId) {
        SampleChatFragment chat = new SampleChatFragment();
        chat.setArguments(ChatFragment.args(chatId));
        getParentFragmentManager().beginTransaction().replace(android.R.id.content, chat).addToBackStack(null).commit();
    }
    @Override protected void openRequest(String id) {
        SampleRequestDetailFragment detail = new SampleRequestDetailFragment();
        Bundle args = new Bundle();
        args.putString(RequestDetailFragment.ARG_ID, id);
        detail.setArguments(args);
        getParentFragmentManager().beginTransaction().replace(android.R.id.content, detail).addToBackStack(null).commit();
    }
}
