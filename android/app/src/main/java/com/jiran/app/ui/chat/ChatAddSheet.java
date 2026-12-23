package com.jiran.app.ui.chat;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.jiran.app.databinding.SheetChatAddBinding;

/** E5.2 "Add to this chat": each row closes the drawer and tells the chat which screen to open. */
public class ChatAddSheet extends BottomSheetDialogFragment {
    private SheetChatAddBinding binding;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = SheetChatAddBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        binding.chatAddClose.setOnClickListener(button -> dismiss());
        binding.chatAddViewing.setOnClickListener(row -> choose(ChatFragment.ACTION_VIEWING));
        binding.chatAddPhoto.setOnClickListener(row -> choose(ChatFragment.ACTION_PHOTO));
        binding.chatAddContract.setOnClickListener(row -> choose(ChatFragment.ACTION_CONTRACT));
        binding.chatAddGroup.setOnClickListener(row -> choose(ChatFragment.ACTION_GROUP));
    }

    private void choose(String action) {
        Bundle result = new Bundle();
        result.putString(ChatFragment.ADD_ACTION, action);
        dismiss();
        getParentFragmentManager().setFragmentResult(ChatFragment.ADD_RESULT, result);
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
