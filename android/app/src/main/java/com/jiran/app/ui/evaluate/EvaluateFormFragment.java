package com.jiran.app.ui.evaluate;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import com.jiran.app.R;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.data.UnitEvaluationRepository;
import com.jiran.app.databinding.ItemEvaluateFormBinding;
import com.jiran.app.databinding.ItemGroupRowBinding;
import com.jiran.app.databinding.ItemGroupStepperBinding;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.domain.profile.Ringgit;
import com.jiran.app.domain.unit.EvaluationRules;
import com.jiran.app.domain.unit.UnitEvaluation;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.listing.BuildingPickerDialog;

/**
 * E9.1 Evaluate a Unit (Figma 39:848): building, rent, rooms and an optional deposit. No AI and no other site.
 * Saved Evaluations are listed first, so a student who comes back from the Housemates tab finds them.
 */
public class EvaluateFormFragment extends UnitScreenFragment {
    private static final String ROOMS = "rooms";
    private static final String BUILDING = "building";
    private static final String AREA = "area";
    private static final String[] TYPES = {"master", "medium", "small"};
    private final ItemGroupStepperBinding[] steppers = new ItemGroupStepperBinding[TYPES.length];
    private ItemEvaluateFormBinding form;
    private LinearLayout saved;
    private int[] rooms = {1, 1, 1};
    private String building = "";
    private String areaId = "";

    @Override protected int title() { return R.string.evaluate_title; }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state == null) { return; }
        rooms = state.getIntArray(ROOMS);
        building = state.getString(BUILDING, "");
        areaId = state.getString(AREA, "");
    }

    @Override public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putIntArray(ROOMS, rooms);
        state.putString(BUILDING, building);
        state.putString(AREA, areaId);
    }

    @Override protected void build() {
        saved = new LinearLayout(requireContext());
        saved.setOrientation(LinearLayout.VERTICAL);
        screen.groupContent.addView(saved);
        form = ItemEvaluateFormBinding.inflate(getLayoutInflater(), screen.groupContent, true);
        form.evaluateBuilding.setOnClickListener(view -> pickBuilding());
        for (int i = 0; i < TYPES.length; i++) {
            int index = i;
            String name = roomName(TYPES[i]);
            steppers[i] = ItemGroupStepperBinding.inflate(getLayoutInflater(), form.evaluateSteppers, true);
            steppers[i].getRoot().setBackgroundResource(R.drawable.bg_divider_bottom);
            steppers[i].stepperTitle.setText(name);
            steppers[i].stepperMinus.setContentDescription(getString(R.string.evaluate_less, name));
            steppers[i].stepperPlus.setContentDescription(getString(R.string.evaluate_more, name));
            steppers[i].stepperMinus.setOnClickListener(view -> change(index, -1));
            steppers[i].stepperPlus.setOnClickListener(view -> change(index, 1));
        }
        banner(screen.groupContent, getString(R.string.evaluate_private), InfoBannerView.Kind.INFO);
        getChildFragmentManager().setFragmentResultListener(BuildingPickerDialog.RESULT_KEY, getViewLifecycleOwner(),
                (key, result) -> {
                    building = result.getString("buildingName", "");
                    areaId = result.getString("areaId", "");
                    form.evaluateBuildingLayout.setError(null);
                    showForm();
                });
    }

    private void pickBuilding() {
        if (getChildFragmentManager().findFragmentByTag(BUILDING) == null) {
            new EvaluationBuildingPicker().show(getChildFragmentManager(), BUILDING);
        }
    }

    private int total() { return rooms[0] + rooms[1] + rooms[2]; }

    private void change(int index, int by) {
        rooms[index] += by;
        showForm();
    }

    private void showForm() {
        form.evaluateBuilding.setText(building);
        for (int i = 0; i < TYPES.length; i++) {
            steppers[i].stepperValue.setText(String.valueOf(rooms[i]));
            steppers[i].stepperMinus.setEnabled(rooms[i] > 0);
            steppers[i].stepperPlus.setEnabled(total() < EvaluationRules.MAX_ROOMS);
        }
        if (total() > 0) { form.evaluateRoomsError.setVisibility(View.GONE); }
    }

    @Override protected void render(GroupRepository.Loaded group, UnitEvaluationRepository.Loaded data) {
        showSaved(data);
        showForm();
        primary(getString(R.string.evaluate_submit), !units.busy(), this::submit);
    }

    private void showSaved(UnitEvaluationRepository.Loaded data) {
        saved.removeAllViews();
        if (data.evaluations.isEmpty()) { return; }
        text(saved, getString(R.string.evaluate_saved), R.style.TextAppearance_Jiran_Label, R.dimen.spacing_4);
        LinearLayout rows = card(saved);
        for (int i = 0; i < data.evaluations.size(); i++) {
            UnitEvaluation unit = data.evaluations.get(i);
            ItemGroupRowBinding row = iconRow(rows, R.drawable.ic_apartment, unit.buildingName,
                    getString(R.string.evaluate_saved_rent, MoneyFormat.ringgit(unit.rentSen)));
            if (i == data.evaluations.size() - 1) { row.getRoot().setBackground(null); }
            row.rowEndIcon.setVisibility(View.VISIBLE);
            tap(row, () -> open(R.id.evaluationFragment, args(unit.id)));
        }
        text(saved, getString(R.string.evaluate_new), R.style.TextAppearance_Jiran_Label, R.dimen.spacing_24);
    }

    private void submit() {
        Long rent = Ringgit.toSen(String.valueOf(form.evaluateRent.getText()));
        String typedDeposit = String.valueOf(form.evaluateDeposit.getText()).trim();
        Long deposit = typedDeposit.isEmpty() ? null : Ringgit.toSen(typedDeposit);
        boolean rentOk = rent != null && rent > 0;
        boolean depositOk = typedDeposit.isEmpty() || deposit != null;
        form.evaluateBuildingLayout.setError(building.isEmpty() ? getString(R.string.evaluate_building_error) : null);
        form.evaluateRentLayout.setError(rentOk ? null : getString(R.string.evaluate_rent_error));
        form.evaluateDepositLayout.setError(depositOk ? null : getString(R.string.evaluate_deposit_error));
        form.evaluateRoomsError.setVisibility(total() == 0 ? View.VISIBLE : View.GONE);
        if (building.isEmpty() || !rentOk || !depositOk || total() == 0) { return; }
        units.create(EvaluationRules.create(building, areaId, rent, deposit, rooms[0], rooms[1], rooms[2]), id -> {
            // Back from the result goes to where the form was opened, not to the filled form.
            androidx.navigation.fragment.NavHostFragment.findNavController(this).popBackStack();
            androidx.navigation.fragment.NavHostFragment.findNavController(this)
                    .navigate(R.id.evaluationFragment, args(id));
        });
    }
}
