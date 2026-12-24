package com.jiran.app.ui.unit;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.jiran.app.R;
import com.jiran.app.databinding.SheetJoinHouseholdBinding;
import com.jiran.app.domain.balance.InviteCodePolicy;

/** Bottom sheet for joining an active Household via a 6-character invite code (E7.2 Row 2, FR5.1). */
public final class JoinHouseholdSheet extends BottomSheetDialogFragment {
    public static final String TAG = "JoinHouseholdSheet";
    private SheetJoinHouseholdBinding binding;
    private UnitViewModel model;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetJoinHouseholdBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        model = new ViewModelProvider(requireActivity()).get(UnitViewModel.class);
        binding.joinHouseholdClose.setOnClickListener(v -> dismiss());
        binding.joinHouseholdSubmit.setOnClickListener(v -> submit());
    }

    private void submit() {
        String raw = binding.joinHouseholdCode.getText() == null
                ? "" : binding.joinHouseholdCode.getText().toString();
        String code = InviteCodePolicy.normalize(raw);
        if (!InviteCodePolicy.isValidFormat(code)) {
            binding.joinHouseholdCodeLayout.setError(getString(R.string.join_household_code_error));
            return;
        }
        binding.joinHouseholdCodeLayout.setError(null);
        String error = model.redeemInviteCode(code);
        if (error != null) {
            binding.joinHouseholdCodeLayout.setError(error);
            return;
        }
        dismiss();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
