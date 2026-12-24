package com.jiran.app.ui.unit;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.TextViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.jiran.app.R;
import com.jiran.app.data.Expense;
import com.jiran.app.data.FirestoreProfileRepository;
import com.jiran.app.data.Household;
import com.jiran.app.data.ProfileRepository;
import com.jiran.app.data.UnitCommuteGateway;
import com.jiran.app.databinding.FragmentUnitBinding;
import com.jiran.app.databinding.ItemExpenseBinding;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.ui.auth.LauncherActivity;
import com.jiran.app.ui.common.JiranSnackbar;
import com.jiran.app.ui.route.TransitRouteFragment;
import java.util.List;

/** Unit tab: Household Money (E7.3, FR5.1), plus P1 placeholders for Chores (E7.5) and House rules (E7.6). */
public class UnitFragment extends Fragment {
    private static final String SUBTAB_KEY = "unit_subtab";
    private static final int TAB_MONEY = 0;
    public static final int TAB_CHORES = 1;
    public static final int TAB_RULES = 2;

    private FragmentUnitBinding binding;
    private UnitViewModel model;
    private int selectedSubTab = TAB_MONEY;
    private boolean leaving;

    /** Opens on the Chores or House rules part. */
    public static Bundle args(int subTab) {
        Bundle args = new Bundle();
        args.putInt(SUBTAB_KEY, subTab);
        return args;
    }

    protected UnitDataSource createDataSource() {
        return new FirestoreUnitDataSource();
    }

    protected ProfileRepository createProfileRepository() {
        return new FirestoreProfileRepository();
    }

    protected UnitCommuteGateway createCommuteGateway() {
        return new UnitCommuteGateway.Unavailable();
    }

    /** E4.4: the step-by-step public transport route from this Unit. */
    void openRoute(String householdId, String faculty) {
        NavHostFragment.findNavController(this).navigate(R.id.transitRouteFragment,
                TransitRouteFragment.unitArgs(householdId, faculty));
    }

    private void openCommute() {
        Household household = model.household();
        if (household == null || getChildFragmentManager().isStateSaved()
                || getChildFragmentManager().findFragmentByTag(UnitCommuteSheet.TAG) != null) {
            return;
        }
        boolean hasPlace = !TextUtils.isEmpty(household.areaId) || !TextUtils.isEmpty(household.listingId);
        UnitCommuteSheet.create(household.householdId, hasPlace).show(getChildFragmentManager(), UnitCommuteSheet.TAG);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        UnitDataSource dataSource = createDataSource();
        model = new ViewModelProvider(requireActivity(), new ViewModelProvider.Factory() {
            @NonNull
            @Override
            @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
                return (T) new UnitViewModel(dataSource);
            }
        }).get(UnitViewModel.class);
        Bundle from = savedInstanceState != null ? savedInstanceState : getArguments();
        selectedSubTab = from == null ? TAB_MONEY : from.getInt(SUBTAB_KEY, TAB_MONEY);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentUnitBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        ViewCompat.setOnApplyWindowInsetsListener(binding.unitHeader, (target, insets) -> {
            int top = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            target.setPadding(
                    target.getPaddingLeft(),
                    top + getResources().getDimensionPixelSize(R.dimen.spacing_8),
                    target.getPaddingRight(),
                    target.getPaddingBottom());
            return insets;
        });

        binding.unitRetry.setOnClickListener(v -> model.load());
        binding.unitCreateBtn.setOnClickListener(v ->
                new CreateHouseholdSheet().show(getChildFragmentManager(), CreateHouseholdSheet.TAG));
        binding.unitFindRoomBtn.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.roomsFragment));
        binding.unitJoinCodeBtn.setOnClickListener(v ->
                new JoinHouseholdSheet().show(getChildFragmentManager(), JoinHouseholdSheet.TAG));

        binding.unitSubtabMoney.setOnClickListener(v -> selectSubTab(TAB_MONEY));
        binding.unitSubtabChores.setOnClickListener(v -> selectSubTab(TAB_CHORES));
        binding.unitSubtabRules.setOnClickListener(v -> selectSubTab(TAB_RULES));

        binding.unitAddExpenseBtn.setOnClickListener(v ->
                new AddExpenseSheet().show(getChildFragmentManager(), AddExpenseSheet.TAG));
        binding.unitBalancesBtn.setOnClickListener(v ->
                new BalancesSheet().show(getChildFragmentManager(), BalancesSheet.TAG));
        binding.unitMoveOutBtn.setOnClickListener(v ->
                new MoveOutSheet().show(getChildFragmentManager(), MoveOutSheet.TAG));

        binding.unitCommute.setOnClickListener(v -> openCommute());

        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
        ViewCompat.requestApplyInsets(binding.unitHeader);
    }

    @Override
    public void onStart() {
        super.onStart();
        // Also after "no Household": the student may have confirmed a move-in since this tab was last open.
        if (model.household() == null && (model.state() == UnitViewModel.State.LOADING
                || model.state() == UnitViewModel.State.NO_HOUSEHOLD)) {
            model.load();
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(SUBTAB_KEY, selectedSubTab);
    }

    private void selectSubTab(int tab) {
        selectedSubTab = tab;
        renderSubTabs();
    }

    private void render() {
        if (binding == null || leaving) {
            return;
        }
        String toast = model.consumeStatusMessage();
        if (toast != null && getView() != null) {
            JiranSnackbar.make(getView(), toast).show();
        }

        UnitViewModel.State state = model.state();
        if (state == UnitViewModel.State.AUTH) {
            leaving = true;
            startActivity(new Intent(requireContext(), LauncherActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            return;
        }

        binding.unitLoading.setVisibility(state == UnitViewModel.State.LOADING ? View.VISIBLE : View.GONE);
        binding.unitError.setVisibility(state == UnitViewModel.State.ERROR ? View.VISIBLE : View.GONE);
        binding.unitNoHousehold.setVisibility(
                state == UnitViewModel.State.NO_HOUSEHOLD ? View.VISIBLE : View.GONE);
        binding.unitReady.setVisibility(state == UnitViewModel.State.READY ? View.VISIBLE : View.GONE);

        if (state == UnitViewModel.State.ERROR) {
            String message = model.errorMessage();
            if (message != null) {
                binding.unitErrorState.setMessage(message);
            }
            binding.unitClosedBadge.setVisibility(View.GONE);
            binding.unitMoveOutBtn.setVisibility(View.GONE);
            return;
        }
        if (state != UnitViewModel.State.READY) {
            binding.unitTitle.setText(R.string.unit_title);
            binding.unitClosedBadge.setVisibility(View.GONE);
            binding.unitMoveOutBtn.setVisibility(View.GONE);
            return;
        }

        Household household = model.household();
        boolean closed = household != null && "closed".equals(household.status);
        String name = household != null && household.name != null && !household.name.trim().isEmpty()
                ? household.name : getString(R.string.unit_title);
        binding.unitTitle.setText(name);
        binding.unitClosedBadge.setVisibility(closed ? View.VISIBLE : View.GONE);
        binding.unitMoveOutBtn.setVisibility(closed ? View.GONE : View.VISIBLE);
        binding.unitMoveOutBtn.setEnabled(!model.isSaving());
        binding.unitClosedBanner.setVisibility(closed ? View.VISIBLE : View.GONE);
        binding.unitCommute.setVisibility(closed ? View.GONE : View.VISIBLE);
        binding.unitAddExpenseBtn.setEnabled(!closed && !model.isSaving());

        renderBalanceSummary();
        renderExpenses(closed);
        renderSubTabs();
    }

    private void renderSubTabs() {
        styleTab(binding.unitSubtabMoney, selectedSubTab == TAB_MONEY);
        styleTab(binding.unitSubtabChores, selectedSubTab == TAB_CHORES);
        styleTab(binding.unitSubtabRules, selectedSubTab == TAB_RULES);
        binding.unitSectionMoney.setVisibility(selectedSubTab == TAB_MONEY ? View.VISIBLE : View.GONE);
        binding.unitSectionChores.setVisibility(selectedSubTab == TAB_CHORES ? View.VISIBLE : View.GONE);
        binding.unitSectionRules.setVisibility(selectedSubTab == TAB_RULES ? View.VISIBLE : View.GONE);
    }

    private void styleTab(TextView tab, boolean active) {
        tab.setBackgroundResource(active ? R.drawable.bg_tab_underline : 0);
        tab.setTextColor(ContextCompat.getColor(
                requireContext(), active ? R.color.color_text_primary : R.color.color_text_secondary));
    }

    private void renderBalanceSummary() {
        long net = model.myBalanceSen();
        if (net > 0L) {
            binding.unitNetBalance.setText(getString(R.string.unit_balance_owed_to_you, MoneyFormat.ringgit(net)));
            binding.unitNetBalance.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.color_status_success_text));
        } else if (net < 0L) {
            binding.unitNetBalance.setText(getString(R.string.unit_balance_you_owe, MoneyFormat.ringgit(-net)));
            binding.unitNetBalance.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.color_status_danger_text));
        } else {
            binding.unitNetBalance.setText(R.string.unit_balance_settled);
            binding.unitNetBalance.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.color_text_primary));
        }
    }

    private void renderExpenses(boolean closed) {
        List<Expense> expenses = model.expenses();
        binding.unitExpensesList.removeAllViews();
        if (expenses.isEmpty()) {
            binding.unitExpensesEmpty.setVisibility(View.VISIBLE);
            return;
        }
        binding.unitExpensesEmpty.setVisibility(View.GONE);
        String me = model.currentUid();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (Expense expense : expenses) {
            ItemExpenseBinding row = ItemExpenseBinding.inflate(inflater, binding.unitExpensesList, false);
            row.expenseTitle.setText(expense.description);
            row.expenseAmount.setText(MoneyFormat.ringgit(expense.amountSen));
            int count = expense.splitAmong == null ? 0 : expense.splitAmong.size();
            String payer = MoneyFormat.memberLabel(expense.paidByUid, me);
            row.expenseMeta.setText(getString(R.string.unit_expense_paid_by, payer)
                    + " · " + getString(R.string.unit_expense_share_count, count));

            if (expense.settled) {
                TextViewCompat.setTextAppearance(row.expenseStatusBadge, R.style.TextAppearance_Jiran_Caption);
                row.expenseStatusBadge.setBackgroundResource(R.drawable.bg_badge_success);
                row.expenseStatusBadge.setTextColor(
                        ContextCompat.getColor(requireContext(), R.color.color_status_success_text));
                row.expenseStatusBadge.setCompoundDrawablesRelativeWithIntrinsicBounds(
                        R.drawable.ic_check, 0, 0, 0);
                TextViewCompat.setCompoundDrawableTintList(row.expenseStatusBadge,
                        ContextCompat.getColorStateList(requireContext(), R.color.color_status_success_text));
                row.expenseStatusBadge.setText(R.string.unit_status_settled);
                row.expenseSettleBtn.setVisibility(View.GONE);
            } else {
                row.expenseStatusBadge.setBackgroundResource(R.drawable.bg_badge_warning);
                row.expenseStatusBadge.setTextColor(
                        ContextCompat.getColor(requireContext(), R.color.color_status_warning_text));
                row.expenseStatusBadge.setCompoundDrawablesRelativeWithIntrinsicBounds(
                        R.drawable.ic_schedule, 0, 0, 0);
                TextViewCompat.setCompoundDrawableTintList(row.expenseStatusBadge,
                        ContextCompat.getColorStateList(requireContext(), R.color.color_status_warning_text));
                row.expenseStatusBadge.setText(R.string.unit_status_unsettled);
                row.expenseSettleBtn.setVisibility(closed ? View.GONE : View.VISIBLE);
                row.expenseSettleBtn.setEnabled(!model.isSaving());
                row.expenseSettleBtn.setOnClickListener(v -> model.markSettled(expense));
            }
            row.expenseDeleteBtn.setVisibility(closed ? View.GONE : View.VISIBLE);
            row.expenseDeleteBtn.setEnabled(!model.isSaving());
            row.expenseDeleteBtn.setOnClickListener(v -> model.deleteExpense(expense));
            binding.unitExpensesList.addView(row.getRoot());
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
