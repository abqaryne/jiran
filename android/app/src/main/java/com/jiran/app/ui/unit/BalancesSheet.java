package com.jiran.app.ui.unit;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.jiran.app.R;
import com.jiran.app.databinding.ItemBalanceRowBinding;
import com.jiran.app.databinding.SheetBalancesBinding;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.domain.balance.Transfer;
import java.util.List;
import java.util.Map;

/** Bottom sheet displaying net balance per member and minimal-transfer settle-up suggestions (E7.3, FR5.1). */
public final class BalancesSheet extends BottomSheetDialogFragment {
    public static final String TAG = "BalancesSheet";
    private SheetBalancesBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetBalancesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        UnitViewModel model = new ViewModelProvider(requireActivity()).get(UnitViewModel.class);
        binding.balancesClose.setOnClickListener(v -> dismiss());
        String me = model.currentUid();

        Map<String, Long> balances = model.balances();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        binding.balancesMembersList.removeAllViews();
        for (Map.Entry<String, Long> entry : balances.entrySet()) {
            ItemBalanceRowBinding row = ItemBalanceRowBinding.inflate(
                    inflater, binding.balancesMembersList, false);
            row.balanceRowName.setText(MoneyFormat.memberLabel(entry.getKey(), me));
            long amount = entry.getValue();
            if (amount > 0L) {
                row.balanceRowValue.setText(getString(R.string.balances_owed, MoneyFormat.ringgit(amount)));
                row.balanceRowValue.setTextColor(
                        ContextCompat.getColor(requireContext(), R.color.color_status_success_text));
            } else if (amount < 0L) {
                row.balanceRowValue.setText(getString(R.string.balances_owes, MoneyFormat.ringgit(-amount)));
                row.balanceRowValue.setTextColor(
                        ContextCompat.getColor(requireContext(), R.color.color_status_danger_text));
            } else {
                row.balanceRowValue.setText(R.string.balances_settled);
                row.balanceRowValue.setTextColor(
                        ContextCompat.getColor(requireContext(), R.color.color_text_secondary));
            }
            binding.balancesMembersList.addView(row.getRoot());
        }

        List<Transfer> transfers = model.transfers();
        binding.balancesTransfersList.removeAllViews();
        if (transfers.isEmpty()) {
            binding.balancesTransfersEmpty.setVisibility(View.VISIBLE);
        } else {
            binding.balancesTransfersEmpty.setVisibility(View.GONE);
            for (Transfer transfer : transfers) {
                ItemBalanceRowBinding row = ItemBalanceRowBinding.inflate(
                        inflater, binding.balancesTransfersList, false);
                String from = MoneyFormat.memberLabel(transfer.fromUid, me);
                String to = MoneyFormat.memberLabel(transfer.toUid, me);
                row.balanceRowName.setText(getString(R.string.balances_transfer_line, from, to));
                row.balanceRowValue.setText(MoneyFormat.ringgit(transfer.amountSen));
                row.balanceRowValue.setTextColor(
                        ContextCompat.getColor(requireContext(), R.color.color_text_primary));
                binding.balancesTransfersList.addView(row.getRoot());
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
