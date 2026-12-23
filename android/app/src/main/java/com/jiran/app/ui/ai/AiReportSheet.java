package com.jiran.app.ui.ai;

import android.app.Dialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.firebase.auth.FirebaseAuth;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.jiran.app.R;
import com.jiran.app.data.AiReportRepository;
import com.jiran.app.data.FirestoreAiReportRepository;
import com.jiran.app.databinding.SheetAiReportBinding;
import com.jiran.app.domain.ai.AiFeature;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.common.JiranSnackbar;

/**
 * E8.4 "Report a wrong result" (FR6.3): which AI result, a note, send. Any screen with AI output opens it with
 * {@link #show}; it shows its own confirmation, so the screen needs no other code. Not drawn in Figma; it follows
 * "Report listing" (41:1191).
 */
public final class AiReportSheet extends BottomSheetDialogFragment {
    private static final String TAG = "aiReport";
    private static final String ARG_FEATURE = "feature";
    private static final String ARG_OUTPUT = "outputId";

    private SheetAiReportBinding binding;
    private AiReportViewModel model;
    private FirebaseAuth auth;
    private final FirebaseAuth.AuthStateListener listener = ignored -> {
        if (!model.currentAccount()) {
            if (binding != null) { binding.getRoot().setVisibility(View.INVISIBLE); }
            dismissAllowingStateLoss();
        }
    };

    /** @param outputId the ID of the output, or null when it has none; only a contract check's ID is ever sent */
    public static void show(Fragment host, AiReportRepository repository, AiFeature feature, @Nullable String outputId) {
        FragmentManager manager = host.getChildFragmentManager();
        if (manager.isStateSaved() || manager.findFragmentByTag(TAG) != null) { return; }
        viewModel(host.requireActivity(), repository);
        AiReportSheet sheet = new AiReportSheet();
        Bundle args = new Bundle();
        args.putString(ARG_FEATURE, feature.stored);
        args.putString(ARG_OUTPUT, outputId);
        args.putBoolean("production", repository instanceof FirestoreAiReportRepository);
        sheet.setArguments(args);
        sheet.show(manager, TAG);
    }

    private static AiReportViewModel viewModel(FragmentActivity activity, AiReportRepository repository) {
        return new ViewModelProvider(activity, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new AiReportViewModel(repository, activity.getNoBackupFilesDir().toPath());
            }
        }).get("aiReport:" + (repository instanceof FirestoreAiReportRepository ? "user:" : "preview:")
                + repository.account(), AiReportViewModel.class);
    }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        AiReportRepository repository = new FirestoreAiReportRepository();
        if (requireArguments().getBoolean("production")) {
            auth = FirebaseAuth.getInstance();
        } else {
            // Preview repositories exist only in memory. Never send a restored preview to Firestore.
            repository = (report, callback) -> callback.failed(AiReportRepository.Problem.FAILED);
        }
        model = viewModel(requireActivity(), repository);
        model.open(AiFeature.fromStored(requireArguments().getString(ARG_FEATURE)),
                requireArguments().getString(ARG_OUTPUT));
    }

    @Override public void onStart() {
        super.onStart();
        if (auth != null) {
            listener.onAuthStateChanged(auth);
            auth.addAuthStateListener(listener);
        }
    }

    @Override public void onStop() {
        if (auth != null) { auth.removeAuthStateListener(listener); }
        super.onStop();
    }

    @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle state) {
        BottomSheetDialog dialog = (BottomSheetDialog) super.onCreateDialog(state);
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dialog.getBehavior().setSkipCollapsed(true);
        return dialog;
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = SheetAiReportBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        binding.aiReportProblem.setKind(InfoBannerView.Kind.DANGER);
        binding.aiReportFeatures.check(button(model.feature()));
        binding.aiReportNote.setText(model.note());
        binding.aiReportClose.setOnClickListener(button -> dismiss());
        binding.aiReportFeatures.setOnCheckedChangeListener((group, id) -> model.choose(feature(id)));
        binding.aiReportNote.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) { }

            @Override public void onTextChanged(CharSequence text, int start, int before, int count) { }

            @Override public void afterTextChanged(Editable text) { model.type(text.toString()); }
        });
        binding.aiReportSend.setOnClickListener(button -> model.send());
        binding.aiReportDiscard.setOnClickListener(button -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.ai_report_discard_title)
                .setMessage(R.string.ai_report_discard_message)
                .setNegativeButton(R.string.report_close, null)
                .setPositiveButton(R.string.ai_report_discard, (dialog, which) -> {
                    model.discard();
                    render();
                }).show());
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
    }

    private void render() {
        if (binding == null) { return; }
        AiReportViewModel.Notice notice = model.takeNotice();
        if (notice != AiReportViewModel.Notice.NONE) {
            JiranSnackbar.make(requireActivity().findViewById(android.R.id.content), getString(
                    notice == AiReportViewModel.Notice.SENT ? R.string.report_sent : R.string.ai_report_queued)).show();
            dismissAllowingStateLoss();
            return;
        }
        boolean busy = model.sending();
        setCancelable(!busy);
        // A note given back after a late refusal is not in the field yet.
        if (!model.note().contentEquals(binding.aiReportNote.getText())) { binding.aiReportNote.setText(model.note()); }
        binding.aiReportClose.setEnabled(!busy);
        for (int i = 0; i < binding.aiReportFeatures.getChildCount(); i++) {
            binding.aiReportFeatures.getChildAt(i).setEnabled(!busy);
        }
        binding.aiReportNoteLayout.setEnabled(!busy);
        binding.aiReportSend.setEnabled(model.canSend());
        binding.aiReportDiscard.setVisibility(model.canDiscard() ? View.VISIBLE : View.GONE);
        binding.aiReportDiscard.setEnabled(model.canDiscard());
        binding.aiReportSend.setText(busy ? R.string.report_sending : R.string.report_send);
        AiReportRepository.Problem problem = model.problem();
        binding.aiReportProblem.setVisibility(problem == null ? View.GONE : View.VISIBLE);
        if (problem != null) {
            int message = R.string.ai_report_failed;
            if (problem == AiReportRepository.Problem.SIGN_IN) { message = R.string.ai_report_sign_in; }
            if (problem == AiReportRepository.Problem.UNCONFIRMED) { message = R.string.ai_report_unconfirmed; }
            if (problem == AiReportRepository.Problem.LOCAL_DISCARD) { message = R.string.ai_report_discard_failed; }
            binding.aiReportProblem.setText(getString(message));
        }
    }

    private static int button(AiFeature feature) {
        switch (feature) {
            case SEARCH_FILTERS: return R.id.ai_report_search;
            case MATCH_REASONS: return R.id.ai_report_match;
            default: return R.id.ai_report_contract;
        }
    }

    private static AiFeature feature(int button) {
        if (button == R.id.ai_report_search) { return AiFeature.SEARCH_FILTERS; }
        if (button == R.id.ai_report_match) { return AiFeature.MATCH_REASONS; }
        return AiFeature.CONTRACT_CHECK;
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
