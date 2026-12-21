package com.jiran.app.ui.match;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.jiran.app.R;
import com.jiran.app.data.FirestoreMatchListRepository;
import com.jiran.app.data.MatchListRepository;
import com.jiran.app.databinding.SheetMatchConnectBinding;
import com.jiran.app.domain.match.MatchCandidate;
import com.jiran.app.domain.request.RequestMessage;
import com.jiran.app.ui.common.InfoBannerView;

/** E6.4 Connect (FR3.3): a short message, then the request goes to the other student's Requests inbox (E5.1). */
public class MatchConnectSheet extends BottomSheetDialogFragment {
    public static final String ARG_MATCH = "matchId";

    private SheetMatchConnectBinding binding;
    private MatchListViewModel model;
    private String matchId;

    public static Bundle args(String matchId) {
        Bundle args = new Bundle();
        args.putString(ARG_MATCH, matchId);
        return args;
    }

    protected MatchListRepository createRepository() { return new FirestoreMatchListRepository(); }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        matchId = requireArguments().getString(ARG_MATCH, "");
        model = MatchUi.viewModel(this, createRepository());
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = SheetMatchConnectBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        MatchCandidate match = model.find(matchId);
        if (match == null || !match.canConnect()) {
            dismissAllowingStateLoss();
            return;
        }
        binding.matchConnectTitle.setText(getString(R.string.match_connect_title, MatchText.initials(match)));
        binding.matchConnectInfo.setKind(InfoBannerView.Kind.INFO);
        binding.matchConnectInfo.setText(getString(R.string.match_connect_info));
        binding.matchConnectClose.setOnClickListener(button -> dismiss());
        binding.matchConnectMessage.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable text) {
                binding.matchConnectSend.setEnabled(RequestMessage.valid(text.toString()));
            }
        });
        binding.matchConnectSend.setOnClickListener(button -> {
            Editable text = binding.matchConnectMessage.getText();
            if (text != null && model.connect(matchId, text.toString())) { dismiss(); }
        });
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
