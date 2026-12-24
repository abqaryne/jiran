package com.jiran.app.ui.unit;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.jiran.app.R;
import com.jiran.app.databinding.SheetUnitCommuteBinding;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.profile.ProfileText;

/**
 * E7.3 (FR4.3): the "Getting to [faculty]" guide of Room details (E4.2), from the student's own Unit. Opened from the
 * Unit tab, so only a Household member reaches it. Estimates load when the sheet opens, never with the tab (NFR1).
 */
public final class UnitCommuteSheet extends BottomSheetDialogFragment {
    public static final String TAG = "UnitCommuteSheet";
    private static final String ARG_HOUSEHOLD = "householdId";
    private static final String ARG_HAS_PLACE = "hasPlace";
    private SheetUnitCommuteBinding binding;
    private UnitCommuteViewModel model;

    /** @param hasPlace false when the Household has neither an area nor a Listing */
    static UnitCommuteSheet create(String householdId, boolean hasPlace) {
        Bundle args = new Bundle();
        args.putString(ARG_HOUSEHOLD, householdId);
        args.putBoolean(ARG_HAS_PLACE, hasPlace);
        UnitCommuteSheet sheet = new UnitCommuteSheet();
        sheet.setArguments(args);
        return sheet;
    }

    private UnitFragment unit() { return (UnitFragment) requireParentFragment(); }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        Bundle args = requireArguments();
        model = new ViewModelProvider(this, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new UnitCommuteViewModel(unit().createProfileRepository(), unit().createCommuteGateway(),
                        args.getString(ARG_HOUSEHOLD, ""), args.getBoolean(ARG_HAS_PLACE));
            }
        }).get(UnitCommuteViewModel.class);
    }

    @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle state) {
        BottomSheetDialog dialog = (BottomSheetDialog) super.onCreateDialog(state);
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dialog.getBehavior().setSkipCollapsed(true);
        return dialog;
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = SheetUnitCommuteBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        binding.unitCommuteClose.setOnClickListener(button -> dismiss());
        binding.unitCommuteRetry.setOnClickListener(button -> model.retry());
        binding.unitCommuteRows.setOnTransit(() -> {
            unit().openRoute(requireArguments().getString(ARG_HOUSEHOLD, ""), faculty());
            dismiss();
        });
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
    }

    private String faculty() { return ProfileText.faculty(requireContext(), model.faculty()); }

    private void render() {
        UnitCommuteViewModel.State state = model.state();
        boolean ready = state == UnitCommuteViewModel.State.READY;
        boolean failed = state == UnitCommuteViewModel.State.ERROR;
        binding.unitCommuteTitle.setText(model.faculty().isEmpty() ? getString(R.string.room_details_commute_title_none)
                : getString(R.string.room_details_commute_title, faculty()));
        binding.unitCommuteRows.setVisibility(ready ? View.VISIBLE : View.GONE);
        binding.unitCommuteMessage.setVisibility(ready ? View.GONE : View.VISIBLE);
        binding.unitCommuteRetry.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (ready) {
            binding.unitCommuteRows.show(model.summary());
            return;
        }
        binding.unitCommuteMessage.setKind(failed ? InfoBannerView.Kind.WARNING : InfoBannerView.Kind.INFO);
        binding.unitCommuteMessage.setText(getString(message(state)));
    }

    private static int message(UnitCommuteViewModel.State state) {
        switch (state) {
            case LOADING: return R.string.commute_card_loading;
            case NO_FACULTY: return R.string.room_details_commute_no_faculty;
            case NO_AREA: return R.string.unit_commute_no_area;
            case ERROR: return R.string.commute_card_error;
            default: return R.string.unit_commute_unavailable;
        }
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
