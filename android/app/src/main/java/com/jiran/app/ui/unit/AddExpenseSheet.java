package com.jiran.app.ui.unit;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.chip.Chip;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.jiran.app.R;
import com.jiran.app.data.Expense;
import com.jiran.app.data.Household;
import com.jiran.app.databinding.SheetAddExpenseBinding;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.domain.profile.Ringgit;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Bottom sheet for adding an expense split equally, by amount, or by percent (E7.3, FR5.1). */
public final class AddExpenseSheet extends BottomSheetDialogFragment {
    public static final String TAG = "AddExpenseSheet";
    private static final String ARG_EXPENSE_ID = "expense_id";

    /** Opens the sheet in edit mode for an existing unsettled expense. */
    public static AddExpenseSheet forExpense(String expenseId) {
        AddExpenseSheet sheet = new AddExpenseSheet();
        Bundle args = new Bundle();
        args.putString(ARG_EXPENSE_ID, expenseId);
        sheet.setArguments(args);
        return sheet;
    }

    private SheetAddExpenseBinding binding;
    private UnitViewModel model;
    private Expense editingExpense;
    private final Map<String, TextInputEditText> customFields = new LinkedHashMap<>();
    private final Map<Integer, String> payerChipToUid = new LinkedHashMap<>();
    private List<String> payers = new ArrayList<>();
    private List<String> members = new ArrayList<>();
    private Map<String, Long> roomPrices = new LinkedHashMap<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetAddExpenseBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        model = new ViewModelProvider(requireActivity()).get(UnitViewModel.class);
        Household household = model.household();
        if (household == null || household.memberUids == null || household.memberUids.isEmpty()) {
            dismiss();
            return;
        }
        payers = new ArrayList<>(household.memberUids);
        members = new ArrayList<>(model.expenseParticipants());
        roomPrices = model.roomPricesByUid();
        binding.modeRoomPrice.setVisibility(roomPrices.isEmpty() ? View.GONE : View.VISIBLE);

        String editId = getArguments() == null ? null : getArguments().getString(ARG_EXPENSE_ID);
        if (editId != null) {
            for (Expense item : model.expenses()) {
                if (editId.equals(item.expenseId)) {
                    editingExpense = item;
                    break;
                }
            }
        }
        populatePayers();
        if (editingExpense != null) {
            prefillForEdit(editingExpense);
        }
        binding.addExpenseClose.setOnClickListener(v -> dismiss());
        binding.addExpenseModeGroup.setOnCheckedStateChangeListener((group, checkedIds) -> rebuildCustomFields());
        binding.addExpenseSave.setOnClickListener(v -> save());
    }

    private void populatePayers() {
        binding.addExpensePayerGroup.removeAllViews();
        payerChipToUid.clear();
        String me = model.currentUid();
        for (String uid : payers) {
            Chip chip = new Chip(requireContext());
            int id = View.generateViewId();
            chip.setId(id);
            chip.setCheckable(true);
            chip.setText(MoneyFormat.memberLabel(uid, me));
            chip.setEnsureMinTouchTargetSize(true);
            if ((editingExpense != null && uid.equals(editingExpense.paidByUid))
                    || (editingExpense == null
                            && (uid.equals(me) || binding.addExpensePayerGroup.getCheckedChipId() == View.NO_ID))) {
                chip.setChecked(true);
            }
            payerChipToUid.put(id, uid);
            binding.addExpensePayerGroup.addView(chip);
        }
    }

    private UnitViewModel.SplitMode selectedMode() {
        int id = binding.addExpenseModeGroup.getCheckedChipId();
        if (id == R.id.mode_amount) {
            return UnitViewModel.SplitMode.AMOUNT;
        }
        if (id == R.id.mode_percent) {
            return UnitViewModel.SplitMode.PERCENT;
        }
        if (id == R.id.mode_room_price) {
            return UnitViewModel.SplitMode.ROOM_PRICE;
        }
        return UnitViewModel.SplitMode.EQUAL;
    }

    private void rebuildCustomFields() {
        UnitViewModel.SplitMode mode = selectedMode();
        customFields.clear();
        binding.addExpenseCustomContainer.removeAllViews();
        if (mode == UnitViewModel.SplitMode.EQUAL) {
            binding.addExpenseCustomContainer.setVisibility(View.GONE);
            return;
        }
        binding.addExpenseCustomContainer.setVisibility(View.VISIBLE);
        int topMargin = getResources().getDimensionPixelSize(R.dimen.spacing_8);
        String me = model.currentUid();
        long roomTotalSen = 0L;
        for (String uid : members) {
            TextInputLayout layout = new TextInputLayout(requireContext());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.topMargin = topMargin;
            layout.setLayoutParams(params);
            String label = MoneyFormat.memberLabel(uid, me);
            boolean isAmountMode = mode == UnitViewModel.SplitMode.AMOUNT
                    || mode == UnitViewModel.SplitMode.ROOM_PRICE;
            layout.setHint(getString(isAmountMode
                    ? R.string.add_expense_custom_hint_amount
                    : R.string.add_expense_custom_hint_percent, label));

            TextInputEditText input = new TextInputEditText(layout.getContext());
            input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                    | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
            input.setMaxLines(1);
            if (mode == UnitViewModel.SplitMode.ROOM_PRICE) {
                long priceSen = roomPrices.getOrDefault(uid, 0L);
                roomTotalSen += priceSen;
                input.setText(formatSenDecimal(priceSen));
            }
            layout.addView(input);

            customFields.put(uid, input);
            binding.addExpenseCustomContainer.addView(layout);
        }
        if (mode == UnitViewModel.SplitMode.ROOM_PRICE && roomTotalSen > 0L) {
            String currentAmount = binding.addExpenseAmount.getText() == null
                    ? "" : binding.addExpenseAmount.getText().toString().trim();
            if (currentAmount.isEmpty()) {
                binding.addExpenseAmount.setText(formatSenDecimal(roomTotalSen));
            }
        }
    }

    private void save() {
        binding.addExpenseError.setVisibility(View.GONE);
        String title = binding.addExpenseName.getText() == null
                ? "" : binding.addExpenseName.getText().toString().trim();
        String amountText = binding.addExpenseAmount.getText() == null
                ? "" : binding.addExpenseAmount.getText().toString();
        Long amountSen = Ringgit.toSen(amountText);
        if (amountSen == null || amountSen <= 0L) {
            showError(getString(R.string.add_expense_amount_error));
            return;
        }
        String payerUid = payerChipToUid.get(binding.addExpensePayerGroup.getCheckedChipId());
        UnitViewModel.SplitMode mode = selectedMode();
        Map<String, Long> customAmounts = null;
        Map<String, Integer> customBp = null;

        if (mode == UnitViewModel.SplitMode.AMOUNT || mode == UnitViewModel.SplitMode.ROOM_PRICE) {
            customAmounts = new LinkedHashMap<>();
            for (Map.Entry<String, TextInputEditText> entry : customFields.entrySet()) {
                String raw = entry.getValue().getText() == null ? "" : entry.getValue().getText().toString();
                Long sen = Ringgit.toSen(raw);
                if (sen == null) {
                    showError(getString(R.string.add_expense_custom_amount_error));
                    return;
                }
                customAmounts.put(entry.getKey(), sen);
            }
        } else if (mode == UnitViewModel.SplitMode.PERCENT) {
            customBp = new LinkedHashMap<>();
            for (Map.Entry<String, TextInputEditText> entry : customFields.entrySet()) {
                String raw = entry.getValue().getText() == null ? "" : entry.getValue().getText().toString().trim();
                Integer bp = parseBasisPoints(raw);
                if (bp == null) {
                    showError(getString(R.string.add_expense_percent_error));
                    return;
                }
                customBp.put(entry.getKey(), bp);
            }
        }

        String error = editingExpense != null
                ? model.editExpense(editingExpense, title, amountSen, payerUid, members, mode, customAmounts, customBp)
                : model.addExpense(title, amountSen, payerUid, members, mode, customAmounts, customBp);
        if (error != null) {
            showError(error);
            return;
        }
        dismiss();
    }

    private void prefillForEdit(Expense expense) {
        binding.addExpenseName.setText(expense.description);
        binding.addExpenseAmount.setText(formatSenDecimal(expense.amountSen));
        if (expense.splitAmong != null && !expense.splitAmong.isEmpty()) {
            binding.addExpenseModeGroup.check(R.id.mode_amount);
            rebuildCustomFields();
            for (Expense.Share share : expense.splitAmong) {
                TextInputEditText field = customFields.get(share.uid);
                if (field != null) {
                    field.setText(formatSenDecimal(share.shareSen));
                }
            }
        }
    }

    private void showError(String message) {
        binding.addExpenseError.setText(message);
        binding.addExpenseError.setVisibility(View.VISIBLE);
    }

    private static String formatSenDecimal(long sen) {
        return String.format(Locale.US, "%d.%02d", sen / 100L, sen % 100L);
    }

    /** Parses a percentage string ("33.33", "50") into integer basis points (0..10000), or null if invalid. */
    private static Integer parseBasisPoints(String raw) {
        if (raw == null || !raw.matches("\\d{1,3}(\\.\\d{1,2})?")) {
            return null;
        }
        try {
            int bp = new BigDecimal(raw).movePointRight(2)
                    .setScale(0, RoundingMode.UNNECESSARY).intValueExact();
            return bp >= 0 && bp <= 10000 ? bp : null;
        } catch (ArithmeticException ex) {
            return null;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
