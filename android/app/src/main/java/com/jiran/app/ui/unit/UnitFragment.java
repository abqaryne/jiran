package com.jiran.app.ui.unit;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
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
import com.jiran.app.data.WorkerUnitCommuteGateway;
import com.jiran.app.databinding.FragmentUnitBinding;
import com.jiran.app.databinding.ItemExpenseBinding;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.ui.auth.LauncherActivity;
import com.jiran.app.ui.common.AvatarView;
import com.jiran.app.ui.common.JiranSnackbar;
import com.jiran.app.ui.common.ListRowView;
import com.jiran.app.ui.route.TransitRouteFragment;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

/** Unit tab: Household Money (E7.3, FR5.1), Chores (E7.5) and House rules (E7.6). */
public class UnitFragment extends Fragment {
    private static final String SUBTAB_KEY = "unit_subtab";
    private static final String SHOW_ALL_KEY = "unit_show_all";
    private static final int LATEST = 2;
    private static final int AVATARS = 4;
    private static final int TAB_MONEY = 0;
    public static final int TAB_CHORES = 1;
    public static final int TAB_RULES = 2;

    private FragmentUnitBinding binding;
    private UnitViewModel model;
    private int selectedSubTab = TAB_MONEY;
    private boolean leaving;
    private boolean showAll;
    private OnBackPressedCallback closeAll;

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
        return new WorkerUnitCommuteGateway();
    }

    protected Class<? extends ChoresActivity> choresScreen() {
        return ChoresActivity.class;
    }

    protected Class<? extends HouseRulesActivity> houseRulesScreen() {
        return HouseRulesActivity.class;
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
        showAll = savedInstanceState != null ? savedInstanceState.getBoolean(SHOW_ALL_KEY)
                : from != null && from.containsKey(SUBTAB_KEY);
        closeAll = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                openAll(false, selectedSubTab);
            }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(this, closeAll);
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
        binding.unitFormGroupBtn.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.groupCreateFragment));
        binding.unitJoinCodeBtn.setOnClickListener(v ->
                new JoinHouseholdSheet().show(getChildFragmentManager(), JoinHouseholdSheet.TAG));

        binding.unitSubtabMoney.setOnClickListener(v -> selectSubTab(TAB_MONEY));
        binding.unitSubtabChores.setOnClickListener(v -> {
            if (model.household() != null) {
                startActivity(new Intent(requireContext(), choresScreen())
                        .putExtra(ChoresActivity.HOME, model.household().householdId));
            }
        });
        binding.unitSubtabRules.setOnClickListener(v -> {
            if (model.household() != null) {
                startActivity(new Intent(requireContext(), houseRulesScreen())
                        .putExtra(HouseRulesActivity.HOME, model.household().householdId));
            }
        });

        binding.unitAddExpenseBtn.setOnClickListener(v ->
                new AddExpenseSheet().show(getChildFragmentManager(), AddExpenseSheet.TAG));
        binding.unitBalancesBtn.setOnClickListener(v ->
                new BalancesSheet().show(getChildFragmentManager(), BalancesSheet.TAG));

        binding.unitCommute.setOnClickListener(v -> openCommute());
        binding.unitCommuteRow.setCardIcon(R.drawable.ic_directions_bus);
        binding.unitBack.setOnClickListener(v -> openAll(false, selectedSubTab));
        binding.unitSettings.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.householdSettingsFragment));
        binding.unitQuickAdd.setOnClickListener(v ->
                new AddExpenseSheet().show(getChildFragmentManager(), AddExpenseSheet.TAG));
        binding.unitQuickSettle.setOnClickListener(v ->
                new BalancesSheet().show(getChildFragmentManager(), BalancesSheet.TAG));
        binding.unitMoneyHeader.setOnActionClickListener(v -> openAll(true, TAB_MONEY));
        binding.unitTogetherHeader.setOnActionClickListener(v -> openAll(true, TAB_CHORES));
        binding.unitChoreRow.setOnClickListener(v -> openAll(true, TAB_CHORES));
        binding.unitRuleRow.setOnClickListener(v -> openAll(true, TAB_RULES));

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
        outState.putBoolean(SHOW_ALL_KEY, showAll);
    }

    private void openAll(boolean open, int tab) {
        showAll = open;
        selectedSubTab = tab;
        render();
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
        boolean ready = state == UnitViewModel.State.READY;
        if (ready && model.household() != null && (selectedSubTab == TAB_CHORES || selectedSubTab == TAB_RULES)) {
            // Chores and House rules are their own screens: Back must return to the overview, not to Money.
            boolean chores = selectedSubTab == TAB_CHORES;
            selectedSubTab = TAB_MONEY;
            showAll = false;
            (chores ? binding.unitSubtabChores : binding.unitSubtabRules).performClick();
        }
        boolean all = ready && showAll;
        closeAll.setEnabled(all);
        binding.unitReady.setVisibility(all ? View.VISIBLE : View.GONE);
        binding.unitOverview.setVisibility(ready && !all ? View.VISIBLE : View.GONE);
        binding.unitBack.setVisibility(all ? View.VISIBLE : View.GONE);
        binding.unitSettings.setVisibility(ready && !all ? View.VISIBLE : View.GONE);
        binding.unitHousehold.setVisibility(ready && !all ? View.VISIBLE : View.GONE);
        binding.unitChoose.setVisibility(state == UnitViewModel.State.NO_HOUSEHOLD ? View.VISIBLE : View.GONE);
        TextViewCompat.setTextAppearance(binding.unitTitle,
                all ? R.style.TextAppearance_Jiran_Title : R.style.TextAppearance_Jiran_Headline);

        if (state == UnitViewModel.State.ERROR) {
            String message = model.errorMessage();
            if (message != null) {
                binding.unitErrorState.setMessage(message);
            }
            binding.unitClosedBadge.setVisibility(View.GONE);
            return;
        }
        if (state != UnitViewModel.State.READY) {
            binding.unitTitle.setText(R.string.unit_title);
            binding.unitClosedBadge.setVisibility(View.GONE);
            return;
        }

        Household household = model.household();
        boolean closed = household != null && "closed".equals(household.status);
        String name = household != null && household.name != null && !household.name.trim().isEmpty()
                ? household.name : getString(R.string.unit_title);
        binding.unitTitle.setText(all ? name : getString(R.string.unit_title));
        binding.unitOverviewClosed.setVisibility(closed ? View.VISIBLE : View.GONE);
        binding.unitQuickAdd.setEnabled(!closed && !model.isSaving());
        if (household != null) {
            renderWho(household, name);
        }
        renderOverview();
        binding.unitClosedBadge.setVisibility(closed ? View.VISIBLE : View.GONE);
        binding.unitClosedBanner.setVisibility(closed ? View.VISIBLE : View.GONE);
        binding.unitCommute.setVisibility(closed ? View.GONE : View.VISIBLE);
        binding.unitAddExpenseBtn.setEnabled(!closed && !model.isSaving());

        renderBalanceSummary();
        renderExpenses(closed);
        renderSubTabs();
    }

    private void renderWho(Household household, String name) {
        List<String> members = household.memberUids;
        binding.unitName.setText(name);
        String count = getResources().getQuantityString(R.plurals.unit_housemates, members.size(), members.size());
        binding.unitSince.setText(household.createdAt == null ? count : getString(R.string.unit_since, count,
                new SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(household.createdAt)));
        binding.unitAvatars.removeAllViews();
        int overlap = getResources().getDimensionPixelSize(R.dimen.spacing_8);
        for (int i = 0; i < Math.min(AVATARS, members.size()); i++) {
            AvatarView avatar = new AvatarView(requireContext());
            avatar.setInitial(UnitOverview.initial(
                    members.get(i), model.currentUid(), model.anonymousOccupantLabelsByUid()));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.setMarginStart(i == 0 ? 0 : -overlap);
            binding.unitAvatars.addView(avatar, params);
        }
    }

    private void renderOverview() {
        String me = model.currentUid();
        long net = model.myBalanceSen();
        List<String> others = UnitOverview.others(
                model.transfers(), me, model.anonymousOccupantLabelsByUid());
        binding.unitOwedLabel.setText(net < 0L ? R.string.unit_owe_label : R.string.unit_owed_label);
        binding.unitOwedValue.setText(MoneyFormat.ringgit(Math.abs(net)));
        binding.unitOwedDetail.setText(others.isEmpty() ? getString(R.string.unit_owed_none)
                : TextUtils.join(", ", others));

        UnitExtras extras = model.extras();
        boolean rent = extras.rentSen > 0L;
        binding.unitRentValue.setText(rent ? MoneyFormat.ringgit(extras.rentSen) : getString(R.string.unit_rent_none));
        binding.unitRentDetail.setText(rent ? extras.rentDetail : getString(R.string.unit_rent_none_detail));

        boolean chore = !extras.chore.isEmpty();
        binding.unitChoreRow.setCardIcon(R.drawable.ic_cleaning_services);
        binding.unitChoreRow.setTitle(chore ? extras.chore : getString(R.string.unit_tab_chores));
        binding.unitChoreRow.setSubtitle(chore ? extras.choreDetail : getString(R.string.unit_open_chores));
        binding.unitChoreRow.setTrailing(extras.choreDue);
        boolean rule = !extras.rule.isEmpty();
        binding.unitRuleRow.setCardIcon(R.drawable.ic_gavel);
        binding.unitRuleRow.setTitle(rule ? extras.rule : getString(R.string.unit_tab_rules));
        binding.unitRuleRow.setSubtitle(rule ? extras.ruleDetail : getString(R.string.unit_open_rules));

        renderLatest(me);
    }

    private void renderLatest(String me) {
        List<Expense> expenses = model.expenses();
        binding.unitLatestExpenses.removeAllViews();
        int shown = Math.min(LATEST, expenses.size());
        for (int i = 0; i < shown; i++) {
            Expense expense = expenses.get(i);
            ListRowView row = new ListRowView(requireContext());
            row.setCardIcon(UnitOverview.icon(expense.description));
            row.setTitle(expense.description);
            row.setSubtitle(getString(R.string.unit_expense_paid_by, MoneyFormat.memberLabel(expense.paidByUid, me))
                    + " · " + getString(UnitOverview.equalSplit(expense) ? R.string.unit_split_equal
                            : R.string.unit_split_custom));
            row.setTrailing(MoneyFormat.ringgit(expense.amountSen));
            row.setDividerVisible(i < shown - 1);
            row.setOnClickListener(v -> openAll(true, TAB_MONEY));
            binding.unitLatestExpenses.addView(row);
        }
        if (shown == 0) {
            ListRowView empty = new ListRowView(requireContext());
            empty.setCardIcon(R.drawable.ic_receipt_long);
            empty.setTitle(getString(R.string.unit_expenses_empty_title));
            empty.setSubtitle(getString(R.string.unit_expenses_empty_body));
            empty.setDividerVisible(false);
            binding.unitLatestExpenses.addView(empty);
        }
    }

    private void renderSubTabs() {
        styleTab(binding.unitSubtabMoney, selectedSubTab == TAB_MONEY);
        styleTab(binding.unitSubtabChores, false);
        styleTab(binding.unitSubtabRules, false);
        binding.unitSectionMoney.setVisibility(selectedSubTab == TAB_MONEY ? View.VISIBLE : View.GONE);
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
            if (!closed && !expense.settled) {
                row.getRoot().setOnClickListener(v ->
                        AddExpenseSheet.forExpense(expense.expenseId)
                                .show(getChildFragmentManager(), AddExpenseSheet.TAG));
            }
            binding.unitExpensesList.addView(row.getRoot());
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
