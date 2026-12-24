package com.jiran.app.ui.contract;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.jiran.app.R;
import com.jiran.app.data.AiReportRepository;
import com.jiran.app.data.FirestoreAiReportRepository;
import com.jiran.app.data.ContractCheckRepository;
import com.jiran.app.data.WorkerContractCheckRepository;
import com.jiran.app.databinding.FragmentContractResultBinding;
import com.jiran.app.databinding.ItemContractClauseBinding;
import com.jiran.app.domain.ai.AiFeature;
import com.jiran.app.domain.contract.ContractFlag;
import com.jiran.app.domain.contract.ContractProblem;
import com.jiran.app.domain.contract.ContractResult;
import com.jiran.app.ui.ai.AiReportSheet;
import com.jiran.app.ui.auth.LauncherActivity;
import com.jiran.app.ui.common.BadgeView;
import com.jiran.app.ui.common.JiranSnackbar;

/**
 * E8.3 "Contract check · Result" (Figma 31:588, FR6.2, FR6.3). Every clause shows its level as a word, an icon and a
 * colour; the result is labelled AI-generated and not legal advice and is visible only to the uploader. States:
 * loading (skeleton), result, empty, error with "Try again", deleting and deleted.
 */
public class ContractResultFragment extends Fragment {

    private FragmentContractResultBinding binding;
    private ContractCheckViewModel model;
    private boolean leaving;

    protected ContractCheckRepository createRepository() {
        return new WorkerContractCheckRepository(requireContext());
    }

    /** Back to the chat or Profile the check was opened from. */
    protected void leaveFlow() {
        NavHostFragment.findNavController(this).popBackStack(R.id.contractUploadFragment, true);
    }

    protected AiReportRepository createReportRepository() {
        return new FirestoreAiReportRepository();
    }

    /** E8.4 "Report a wrong result" (FR6.3): the report carries this check's ID, never its text. */
    private void openReport() {
        ContractResult result = model.result();
        if (result != null) {
            AiReportSheet.show(this, createReportRepository(), AiFeature.CONTRACT_CHECK, result.checkId);
        }
    }

    @Override
    public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        model = ContractUi.viewModel(this, createRepository());
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentContractResultBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        binding.contractResultBack.setOnClickListener(button -> goBack());
        binding.contractResultReport.setOnClickListener(link -> openReport());
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            target.setPadding(0, bars.top, 0, bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(view);
    }

    private void goBack() {
        requireActivity().getOnBackPressedDispatcher().onBackPressed();
    }

    private void render() {
        if (binding == null || leaving) {
            return;
        }
        ContractCheckViewModel.State state = model.state();
        if (state == ContractCheckViewModel.State.AUTH) {
            leaving = true;
            startActivity(new Intent(requireContext(), LauncherActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            return;
        }
        if (model.takeNotice() == ContractCheckViewModel.Notice.DELETE_FAILED) {
            JiranSnackbar.make(binding.getRoot(), getString(R.string.contract_delete_failed)).show();
        }
        boolean showResult = state == ContractCheckViewModel.State.RESULT
                || (state == ContractCheckViewModel.State.DELETING && model.result() != null && !model.result().isEmpty());
        binding.contractResultContent.setVisibility(showResult ? View.VISIBLE : View.GONE);
        binding.contractResultLoading.setVisibility(state == ContractCheckViewModel.State.LOADING ? View.VISIBLE : View.GONE);
        binding.contractResultMessage.setVisibility(View.GONE);
        binding.contractResultFooter.setVisibility(state == ContractCheckViewModel.State.LOADING
                || state == ContractCheckViewModel.State.IDLE ? View.GONE : View.VISIBLE);
        binding.contractResultPrimary.setEnabled(state != ContractCheckViewModel.State.DELETING);
        binding.contractResultSecondary.setEnabled(state != ContractCheckViewModel.State.DELETING);
        binding.contractResultReport.setEnabled(state != ContractCheckViewModel.State.DELETING);
        binding.contractResultSecondary.setVisibility(View.VISIBLE);
        if (showResult) {
            showResult(model.result());
            footer(backLabel(), this::leaveFlow, R.string.contract_result_delete, this::confirmDelete);
            return;
        }
        switch (state) {
            case EMPTY:
                message(R.drawable.ic_description, R.string.contract_empty_title, R.string.contract_empty_message);
                footer(R.string.contract_result_choose_another, this::goBack, R.string.contract_result_delete,
                        this::confirmDelete);
                break;
            case DELETING:
                message(R.drawable.ic_description, R.string.contract_empty_title, R.string.contract_empty_message);
                break;
            case DELETED:
                message(R.drawable.ic_delete, R.string.contract_deleted_title, R.string.contract_deleted_message);
                footer(backLabel(), this::leaveFlow, 0, null);
                break;
            case ERROR:
                ContractProblem problem = model.problem();
                message(R.drawable.ic_error, ContractUi.errorTitle(problem), ContractUi.errorMessage(problem));
                if (ContractUi.retryHelps(problem)) {
                    footer(R.string.contract_result_try_again, model::retry, backLabel(), this::leaveFlow);
                } else {
                    footer(R.string.contract_result_choose_another, this::goBack, backLabel(), this::leaveFlow);
                }
                break;
            default:
                break;
        }
    }

    private int backLabel() {
        return ContractCheckEntry.source(getArguments()) == ContractCheckEntry.Source.PROFILE
                ? R.string.contract_result_back_to_profile : R.string.contract_result_back_to_chat;
    }

    private void message(int icon, int title, int text) {
        binding.contractResultMessage.setVisibility(View.VISIBLE);
        binding.contractResultMessage.setIcon(icon);
        binding.contractResultMessage.setTitle(getString(title));
        binding.contractResultMessage.setMessage(getString(text));
    }

    /** One main action in brand blue, one quiet action (DESIGN.md "One main action per screen"). */
    private void footer(int primary, Runnable onPrimary, int secondary, @Nullable Runnable onSecondary) {
        binding.contractResultPrimary.setText(primary);
        binding.contractResultPrimary.setOnClickListener(button -> onPrimary.run());
        if (secondary == 0 || onSecondary == null) {
            binding.contractResultSecondary.setVisibility(View.GONE);
        } else {
            binding.contractResultSecondary.setText(secondary);
            binding.contractResultSecondary.setOnClickListener(button -> onSecondary.run());
        }
    }

    private void showResult(ContractResult result) {
        binding.contractResultRedCount.setText(getString(R.string.contract_result_red_flags,
                result.count(ContractFlag.Level.RED_FLAG)));
        binding.contractResultCheckCount.setText(getString(R.string.contract_result_checks,
                result.count(ContractFlag.Level.CHECK)));
        binding.contractResultOkCount.setText(getString(R.string.contract_result_oks,
                result.count(ContractFlag.Level.OK)));
        binding.contractResultAi.setVisibility(result.aiGenerated ? View.VISIBLE : View.GONE);
        binding.contractResultSummary.setText(result.summary);
        binding.contractResultSummary.setVisibility(result.summary.isEmpty() ? View.GONE : View.VISIBLE);
        binding.contractResultClauses.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (ContractFlag flag : result.ordered()) {
            ItemContractClauseBinding row = ItemContractClauseBinding.inflate(inflater, binding.contractResultClauses, true);
            String number = flag.number();
            row.clauseTitle.setText(number.isEmpty() ? flag.heading()
                    : getString(R.string.contract_result_clause, number, flag.heading()));
            row.clauseText.setText(flag.text);
            levelBadge(row.clauseBadge, flag.level);
        }
    }

    /** Red flag, Check or OK: a word, an icon and a colour, never colour alone (DESIGN.md, PRD FR6.2). */
    static void levelBadge(BadgeView badge, ContractFlag.Level level) {
        switch (level) {
            case RED_FLAG:
                badge.setText(R.string.contract_level_red_flag);
                badge.setStatus(BadgeView.Status.DANGER);
                badge.setIcon(R.drawable.ic_flag);
                break;
            case CHECK:
                badge.setText(R.string.contract_level_check);
                badge.setStatus(BadgeView.Status.WARNING);
                badge.setIcon(R.drawable.ic_error);
                break;
            case OK:
            default:
                badge.setText(R.string.contract_level_ok);
                badge.setStatus(BadgeView.Status.SUCCESS);
                badge.setIcon(R.drawable.ic_check);
                break;
        }
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.contract_delete_title)
                .setMessage(R.string.contract_delete_message)
                .setNegativeButton(R.string.contract_delete_cancel, null)
                .setPositiveButton(R.string.contract_delete_confirm, (dialog, which) -> model.delete())
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
