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
import com.jiran.app.databinding.SheetCreateHouseholdBinding;

/** Bottom sheet allowing a student without a Household to create a standalone one (FR5.1). */
public final class CreateHouseholdSheet extends BottomSheetDialogFragment {
    public static final String TAG = "CreateHouseholdSheet";
    private SheetCreateHouseholdBinding binding;
    private UnitViewModel model;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetCreateHouseholdBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        model = new ViewModelProvider(requireActivity()).get(UnitViewModel.class);
        binding.createHouseholdClose.setOnClickListener(v -> dismiss());
        binding.createHouseholdSubmit.setOnClickListener(v -> submit());
    }

    private void submit() {
        String name = binding.createHouseholdName.getText() == null
                ? "" : binding.createHouseholdName.getText().toString().trim();
        if (name.isEmpty() || name.length() > 100) {
            binding.createHouseholdNameLayout.setError(getString(R.string.unit_name_error));
            return;
        }
        binding.createHouseholdNameLayout.setError(null);
        model.createStandaloneHousehold(name);
        dismiss();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
