package com.jiran.app.ui.evaluate;

import android.view.View;
import android.widget.LinearLayout;
import com.jiran.app.R;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.data.UnitEvaluationRepository;
import com.jiran.app.databinding.ItemGroupRowBinding;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.domain.unit.UnitComparison;
import com.jiran.app.domain.unit.UnitEvaluation;
import com.jiran.app.ui.common.InfoBannerView;

/** E9.3 Add another Unit (Figma 240:75): at most three Units. Remove never deletes an Evaluation. */
public class CompareAddFragment extends UnitScreenFragment {
    @Override protected int title() { return R.string.compare_add; }

    @Override protected void render(GroupRepository.Loaded group, UnitEvaluationRepository.Loaded data) {
        LinearLayout content = screen.groupContent;
        content.removeAllViews();
        int count = data.comparison.size();
        boolean full = count >= UnitComparison.MAX_UNITS;
        text(content, getString(R.string.compare_count, count, UnitComparison.MAX_UNITS),
                R.style.TextAppearance_Jiran_Label, R.dimen.spacing_4);
        if (count == 0) {
            text(content, getString(R.string.compare_none), R.style.TextAppearance_Jiran_Meta, R.dimen.spacing_8);
        } else {
            LinearLayout inside = card(content);
            for (String id : data.comparison) { addUnit(inside, data, id, true); }
        }
        if (full) { banner(content, getString(R.string.compare_full), InfoBannerView.Kind.INFO); }
        text(content, getString(R.string.compare_add_section), R.style.TextAppearance_Jiran_Label, R.dimen.spacing_20);
        LinearLayout more = card(content);
        for (UnitEvaluation unit : data.evaluations) {
            if (!data.comparison.contains(unit.id)) { addUnit(more, data, unit.id, false).rowAction.setEnabled(!full); }
        }
        entry(more, R.drawable.ic_calculate, R.string.evaluate_title, R.string.evaluate_entry, R.id.evaluateFormFragment,
                full);
        if (!groupsUnavailable()) {
            entry(more, R.drawable.ic_apartment, R.string.compare_pick, R.string.compare_pick_body,
                    R.id.comparePickFragment, full);
        }
        primary(count < UnitComparison.MIN_UNITS ? getString(R.string.compare_need_two)
                : getString(R.string.compare_submit, count), count >= UnitComparison.MIN_UNITS, this::openCompare);
    }

    private ItemGroupRowBinding addUnit(LinearLayout parent, UnitEvaluationRepository.Loaded data, String id,
            boolean inside) {
        UnitEvaluation unit = data.evaluation(id);
        String name = CompareFragment.name(data, id);
        ItemGroupRowBinding row = iconRow(parent, R.drawable.ic_apartment, name, unit == null
                ? getString(R.string.compare_listing, MoneyFormat.ringgit(data.listing(id).rentSen))
                : getString(R.string.compare_evaluation, MoneyFormat.ringgit(unit.rentSen)));
        com.google.android.material.button.MaterialButton button = inside ? row.rowPrice : row.rowAction;
        button.setVisibility(View.VISIBLE);
        button.setText(inside ? R.string.compare_remove : R.string.compare_add_action);
        button.setContentDescription(getString(inside ? R.string.compare_remove_a11y : R.string.compare_add_a11y, name));
        button.setOnClickListener(view -> units.compare(id, null, !inside));
        return row;
    }

    private void entry(LinearLayout parent, int icon, int title, int body, int destination, boolean full) {
        ItemGroupRowBinding row = iconRow(parent, icon, getString(title), getString(body));
        row.rowEndIcon.setVisibility(View.VISIBLE);
        tap(row, () -> {
            if (full) {
                toast(getString(R.string.compare_full));
            } else {
                open(destination);
            }
        });
    }
}
