package com.jiran.app.ui.unit;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.chip.Chip;
import com.jiran.app.R;
import com.jiran.app.data.Household;
import com.jiran.app.databinding.SheetMoveOutBinding;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.ui.common.InfoBannerView;
import java.util.LinkedHashMap;
import java.util.Map;

/** Bottom sheet for moving out of a Household and handing over the Host role (E7.4, FR5.1). */
public final class MoveOutSheet extends BottomSheetDialogFragment {
    public static final String TAG = "MoveOutSheet";

    private SheetMoveOutBinding binding;
    private UnitViewModel model;
    private final Map<Integer, String> chipToHostUid = new LinkedHashMap<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = SheetMoveOutBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        model = new ViewModelProvider(requireActivity()).get(UnitViewModel.class);
        Household household = model.household();
        if (household == null || household.memberUids == null || "closed".equals(household.status)) {
            dismiss();
            return;
        }

        binding.moveOutClose.setOnClickListener(v -> dismiss());
        long net = model.myBalanceSen();
        if (net != 0L) {
            binding.moveOutBalanceBanner.setKind(InfoBannerView.Kind.WARNING);
            binding.moveOutBalanceBanner.setText(
                    getString(R.string.move_out_unsettled_warning, MoneyFormat.ringgit(net)));
        } else {
            binding.moveOutBalanceBanner.setKind(InfoBannerView.Kind.SUCCESS);
            binding.moveOutBalanceBanner.setText(getString(R.string.move_out_settled_ok));
        }
        boolean lastMember = model.isLastMember();
        binding.moveOutLastMemberBanner.setVisibility(lastMember ? View.VISIBLE : View.GONE);
        binding.moveOutSubmit.setText(
                lastMember ? R.string.move_out_close_household : R.string.move_out_submit);

        if (model.isHost() && !lastMember) {
            binding.moveOutHandoverSection.setVisibility(View.VISIBLE);
            populateHostChoices(household);
        } else {
            binding.moveOutHandoverSection.setVisibility(View.GONE);
        }

        binding.moveOutSubmit.setOnClickListener(v -> confirm());
    }

    private void populateHostChoices(Household household) {
        binding.moveOutHostGroup.removeAllViews();
        chipToHostUid.clear();
        String me = model.currentUid();
        for (String uid : household.memberUids) {
            if (uid.equals(me)) {
                continue;
            }
            Chip chip = new Chip(requireContext());
            int id = View.generateViewId();
            chip.setId(id);
            chip.setCheckable(true);
            chip.setText(MoneyFormat.memberLabel(uid, me));
            chip.setEnsureMinTouchTargetSize(true);
            chipToHostUid.put(id, uid);
            binding.moveOutHostGroup.addView(chip);
        }

        Chip noneChip = new Chip(requireContext());
        int noneId = View.generateViewId();
        noneChip.setId(noneId);
        noneChip.setCheckable(true);
        noneChip.setText(R.string.move_out_handover_none);
        noneChip.setEnsureMinTouchTargetSize(true);
        chipToHostUid.put(noneId, null);
        binding.moveOutHostGroup.addView(noneChip);
    }

    private void confirm() {
        binding.moveOutError.setVisibility(View.GONE);
        String chosenHostUid = null;
        if (model.isHost() && !model.isLastMember()) {
            int checkedId = binding.moveOutHostGroup.getCheckedChipId();
            if (checkedId == View.NO_ID) {
                binding.moveOutError.setText(getString(R.string.move_out_handover_required));
                binding.moveOutError.setVisibility(View.VISIBLE);
                return;
            }
            chosenHostUid = chipToHostUid.get(checkedId);
        }
        String error = model.requestMoveOut(chosenHostUid);
        if (error != null) {
            binding.moveOutError.setText(error);
            binding.moveOutError.setVisibility(View.VISIBLE);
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
