package com.jiran.app.ui.gallery;

import com.jiran.app.data.ChatPhotoGateway;
import com.jiran.app.data.ChatRepository;
import com.jiran.app.ui.chat.ChatFragment;

/** A chat with fictional messages; no Firebase calls. Photos show the "not switched on yet" message. */
public final class SampleChatFragment extends ChatFragment {
    @Override protected ChatRepository createRepository() { return SampleChatRepository.INSTANCE; }
    @Override protected ChatPhotoGateway createPhotoGateway() { return new ChatPhotoGateway.Unavailable(); }
    @Override protected void openGroupScreen(int destination) {
        startActivity(GroupPreviewActivity.intent(requireContext(), destination));
    }
    @Override protected void closeScreen() { getParentFragmentManager().popBackStack(); }
}
