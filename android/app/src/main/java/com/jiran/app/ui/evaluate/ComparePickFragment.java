package com.jiran.app.ui.evaluate;

import android.view.View;
import android.widget.LinearLayout;
import com.jiran.app.R;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.data.UnitEvaluationRepository;
import com.jiran.app.databinding.ItemGroupRowBinding;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.domain.group.TargetUnit;

/** E9.3 "Pick a Listing": a whole Unit posted on Jiran joins the comparison. It does not become the Target Unit. */
public class ComparePickFragment extends UnitScreenFragment {
    @Override protected int title() { return R.string.compare_pick; }

    @Override public void onStart() {
        super.onStart();
        model.loadUnits();
    }

    @Override protected void render(GroupRepository.Loaded group, UnitEvaluationRepository.Loaded data) {
        LinearLayout content = screen.groupContent;
        content.removeAllViews();
        text(content, getString(R.string.group_unit_listed), R.style.TextAppearance_Jiran_Label, R.dimen.spacing_4);
        boolean any = false;
        for (TargetUnit unit : model.units()) {
            if (data.comparison.contains(unit.id)) { continue; }
            any = true;
            ItemGroupRowBinding row = iconRow(card(content), R.drawable.ic_apartment, unit.name,
                    getString(R.string.group_unit_rent, MoneyFormat.ringgit(unit.rentSen)));
            row.getRoot().setBackground(null);
            row.rowEndIcon.setVisibility(View.VISIBLE);
            tap(row, () -> units.compare(unit.id, unit, true, this::closeScreen));
        }
        if (!any) {
            text(content, getString(R.string.compare_pick_none), R.style.TextAppearance_Jiran_Meta, R.dimen.spacing_8);
        }
    }
}
