package com.jiran.app.ui.evaluate;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.jiran.app.R;
import com.jiran.app.data.CommuteSummary;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.data.UnitEvaluationRepository;
import com.jiran.app.databinding.ItemGroupRowBinding;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.Person;
import com.jiran.app.domain.group.TargetUnit;
import com.jiran.app.domain.unit.EvaluationRules;
import com.jiran.app.domain.unit.UnitComparison;
import com.jiran.app.domain.unit.UnitEvaluation;
import com.jiran.app.ui.common.InfoBannerView;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** E9.3 Compare Units (Figma 39:1224): the same facts per Unit, the lowest marked per row, and no winner. */
public class CompareFragment extends UnitScreenFragment {
    private static final String PICKED = "picked";
    private String picked;

    @Override protected int title() { return R.string.compare_title; }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) { picked = state.getString(PICKED); }
    }

    @Override public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(PICKED, picked);
    }

    @Override protected void render(GroupRepository.Loaded group, UnitEvaluationRepository.Loaded data) {
        LinearLayout content = screen.groupContent;
        content.removeAllViews();
        List<String> ids = data.comparison;
        if (ids.size() < UnitComparison.MIN_UNITS) {
            text(content, getString(R.string.compare_empty), R.style.TextAppearance_Jiran_Headline, R.dimen.spacing_8);
            text(content, getString(R.string.compare_empty_body), R.style.TextAppearance_Jiran_Body, R.dimen.spacing_8);
            screen.groupSecondary.setVisibility(View.GONE);
            primary(getString(R.string.compare_add), true, () -> open(R.id.compareAddFragment));
            return;
        }
        for (String id : ids) {
            if (data.evaluation(id) != null) { units.loadCommute(id); }
        }
        if (!ids.contains(picked)) {
            String target = group.group == null || group.group.target == null ? null : group.group.target.id;
            picked = ids.contains(target) ? target : ids.get(0);
        }
        addHeader(content, data);
        addMoney(content, data, R.string.compare_rent, R.string.compare_lowest, column(data, id -> rent(data, id)));
        addMoney(content, data, R.string.compare_deposit, 0, column(data, id -> deposit(data, id)));
        for (Person person : data.people) {
            addCells(content, data, label(data, person, R.string.compare_your_room, R.string.compare_room), 0,
                    column(data, id -> price(group.group, data, id, person.uid)), column(data, id -> null),
                    id -> getString(R.string.group_no_price));
        }
        for (Person person : data.people) {
            addCells(content, data, label(data, person, R.string.compare_your_trip, R.string.compare_trip),
                    R.string.compare_shortest, column(data, id -> minutes(data, id, person.uid)),
                    column(data, id -> fare(data, id, person.uid)),
                    id -> getString(person.uid.equals(data.myUid) && units.commuteLoading(id)
                            ? R.string.evaluate_trip_loading : R.string.evaluate_no_trip));
        }
        text(content, getString(R.string.compare_trip_note), R.style.TextAppearance_Jiran_Meta, R.dimen.spacing_12);
        banner(content, getString(R.string.compare_note), InfoBannerView.Kind.INFO);
        if (data.evaluation(picked) != null) {
            ItemGroupRowBinding row = iconRow(card(content), R.drawable.ic_calculate,
                    getString(R.string.compare_open, name(data, picked)), getString(R.string.compare_open_body));
            row.getRoot().setBackground(null);
            row.rowEndIcon.setVisibility(View.VISIBLE);
            tap(row, () -> open(R.id.evaluationFragment, args(picked)));
        }
        addFooter(group.group, data);
    }

    private interface Value { Long of(String id); }

    private static List<Long> column(UnitEvaluationRepository.Loaded data, Value value) {
        List<Long> values = new ArrayList<>();
        for (String id : data.comparison) { values.add(value.of(id)); }
        return values;
    }

    private static Long rent(UnitEvaluationRepository.Loaded data, String id) {
        UnitEvaluation unit = data.evaluation(id);
        return unit == null ? data.listing(id).rentSen : unit.rentSen;
    }

    private static Long deposit(UnitEvaluationRepository.Loaded data, String id) {
        UnitEvaluation unit = data.evaluation(id);
        return unit == null ? data.listing(id).depositSen : unit.depositSen;
    }

    private static Long price(RentGroup group, UnitEvaluationRepository.Loaded data, String id, String uid) {
        UnitEvaluation unit = data.evaluation(id);
        return unit == null ? UnitComparison.price(data.listing(id), group, uid) : UnitComparison.price(unit, uid);
    }

    private static Long minutes(UnitEvaluationRepository.Loaded data, String id, String uid) {
        CommuteSummary.Option trip = TripText.transit(data.commute(id, uid));
        return trip == null ? null : Long.valueOf(TripText.minutes(trip));
    }

    private static Long fare(UnitEvaluationRepository.Loaded data, String id, String uid) {
        CommuteSummary.Option trip = TripText.transit(data.commute(id, uid));
        return trip == null ? null : trip.perTripCostSen;
    }

    static String name(UnitEvaluationRepository.Loaded data, String id) {
        UnitEvaluation unit = data.evaluation(id);
        return unit == null ? data.listing(id).name : unit.buildingName;
    }

    private String label(UnitEvaluationRepository.Loaded data, Person person, int mine, int other) {
        return person.uid.equals(data.myUid) ? getString(mine) : getString(other, person.name);
    }

    private void addHeader(LinearLayout content, UnitEvaluationRepository.Loaded data) {
        LinearLayout row = tableRow(content, "");
        for (String id : data.comparison) {
            boolean chosen = id.equals(picked);
            TextView cell = cell(row, name(data, id), chosen);
            cell.setCompoundDrawablesRelativeWithIntrinsicBounds(0, chosen ? R.drawable.ic_radio_button_checked
                    : R.drawable.ic_radio_button_unchecked, 0, 0);
            cell.setCompoundDrawableTintList(requireContext().getColorStateList(chosen ? R.color.color_brand_primary
                    : R.color.color_text_secondary));
            cell.setMinHeight(size(R.dimen.touch_target_min));
            cell.setSelected(chosen);
            cell.setOnClickListener(view -> {
                picked = id;
                render(groupData(), units.data());
            });
        }
    }

    private void addMoney(LinearLayout content, UnitEvaluationRepository.Loaded data, int label, int mark,
            List<Long> values) {
        addCells(content, data, getString(label), mark, values, column(data, id -> null),
                id -> getString(R.string.compare_not_stated));
    }

    /** One row. {@code mark} 0 marks nothing; for trips the values are minutes and {@code fares} the second line. */
    private void addCells(LinearLayout content, UnitEvaluationRepository.Loaded data, String label, int mark,
            List<Long> values, List<Long> fares, Function<String, String> missing) {
        boolean trips = mark == R.string.compare_shortest;
        Set<Integer> lowest = UnitComparison.lowest(values);
        LinearLayout row = tableRow(content, label);
        StringBuilder spoken = new StringBuilder(label);
        for (int i = 0; i < values.size(); i++) {
            Long value = values.get(i);
            boolean marked = mark != 0 && lowest.contains(i);
            String shown = value == null ? missing.apply(data.comparison.get(i)) : trips ? getString(R.string.compare_minutes, value.intValue())
                    : MoneyFormat.ringgit(value);
            if (fares.get(i) != null) { shown += "\n" + MoneyFormat.ringgit(fares.get(i)); }
            if (marked) { shown += "\n" + getString(mark); }
            TextView cell = cell(row, shown, marked);
            if (marked) { cell.setTextColor(requireContext().getColor(R.color.color_status_success_text)); }
            cell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            spoken.append(". ").append(name(data, data.comparison.get(i))).append(": ").append(shown.replace("\n", ", "));
        }
        row.setFocusable(true);
        row.setContentDescription(spoken);
    }

    private LinearLayout tableRow(LinearLayout content, String label) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_divider_bottom);
        row.setPadding(0, size(R.dimen.spacing_12), 0, size(R.dimen.spacing_12));
        content.addView(row);
        TextView title = new TextView(requireContext());
        title.setTextAppearance(R.style.TextAppearance_Jiran_Meta);
        title.setText(label);
        title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return row;
    }

    private TextView cell(LinearLayout row, String text, boolean strong) {
        TextView cell = new TextView(requireContext());
        cell.setTextAppearance(strong ? R.style.TextAppearance_Jiran_Label : R.style.TextAppearance_Jiran_Meta);
        cell.setTextColor(requireContext().getColor(R.color.color_text_primary));
        cell.setGravity(Gravity.CENTER);
        cell.setText(text);
        row.addView(cell, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return cell;
    }

    private void addFooter(RentGroup group, UnitEvaluationRepository.Loaded data) {
        secondary(getString(R.string.compare_add), () -> open(R.id.compareAddFragment));
        screen.groupPrimary.setVisibility(groupsUnavailable() ? View.GONE : View.VISIBLE);
        if (groupsUnavailable()) {
            screen.groupFooter.setVisibility(View.VISIBLE);
            return;
        }
        if (group == null) {
            primary(getString(R.string.evaluate_need_group), true, () -> open(R.id.groupCreateFragment));
            return;
        }
        UnitEvaluation unit = data.evaluation(picked);
        boolean current = group.target != null && group.target.id.equals(picked);
        boolean addsUp = unit == null || EvaluationRules.addsUp(unit);
        primary(current ? getString(R.string.evaluate_attached) : addsUp
                ? getString(R.string.compare_use, name(data, picked)) : getString(R.string.compare_not_exact),
                !current && addsUp && group.status == RentGroup.Status.FORMING, () -> use(group));
    }

    private void use(RentGroup group) {
        if (group.target == null) {
            save();
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.group_unit_change_title, name(units.data(), picked)))
                .setMessage(R.string.group_unit_change_body).setNegativeButton(R.string.group_cancel, null)
                .setPositiveButton(R.string.group_unit_change_yes, (dialog, which) -> save()).show();
    }

    private void save() {
        UnitEvaluation unit = units.data().evaluation(picked);
        TargetUnit listing = units.data().listing(picked);
        RentGroup group = model.data().group;
        model.save(unit == null ? GroupRules.target(group, listing) : GroupRules.target(group, unit), this::openGroup);
    }
}
