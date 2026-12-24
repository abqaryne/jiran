package com.jiran.app.ui.group;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.jiran.app.R;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.databinding.ItemGroupRowBinding;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.TargetUnit;

/** E9.2 Pick a Unit (Figma 39:814): a Unit listed on Jiran, or a search in the browser. Jiran copies nothing. */
public class GroupUnitFragment extends GroupScreenFragment {
    private static final String PROPERTY_GURU = "https://www.propertyguru.com.my/property-for-rent";

    @Override protected int title() { return R.string.group_pick_unit; }

    @Override public void onStart() {
        super.onStart();
        model.loadUnits();
    }

    @Override protected void render(GroupRepository.Loaded data) {
        LinearLayout content = screen.groupContent;
        content.removeAllViews();
        text(content, getString(R.string.group_unit_listed), R.style.TextAppearance_Jiran_Label, R.dimen.spacing_4);
        if (model.units().isEmpty()) {
            text(content, getString(R.string.group_unit_none), R.style.TextAppearance_Jiran_Meta, R.dimen.spacing_8);
        }
        for (TargetUnit unit : model.units()) {
            ItemGroupRowBinding row = iconRow(card(content), R.drawable.ic_apartment, unit.name,
                    getString(R.string.group_unit_vacant, GroupText.rooms(requireContext(), unit), unit.vacantRooms)
                            + "\n" + getString(R.string.group_unit_rent, MoneyFormat.ringgit(unit.rentSen)));
            row.getRoot().setBackground(null);
            if (data.group.target != null && data.group.target.id.equals(unit.id)) {
                row.rowBadge.setVisibility(View.VISIBLE);
                row.rowBadge.setIcon(R.drawable.ic_check);
                row.rowBadge.setText(R.string.group_unit_current);
            } else {
                row.rowEndIcon.setVisibility(View.VISIBLE);
                tap(row, () -> choose(unit));
            }
        }
        text(content, getString(R.string.group_unit_else), R.style.TextAppearance_Jiran_Label, R.dimen.spacing_24);
        LinearLayout outside = card(content);
        ItemGroupRowBinding evaluate = iconRow(outside, R.drawable.ic_calculate, getString(R.string.evaluate_title),
                getString(R.string.evaluate_entry));
        evaluate.rowEndIcon.setVisibility(View.VISIBLE);
        tap(evaluate, () -> open(R.id.evaluateFormFragment));
        ItemGroupRowBinding guru = iconRow(outside, R.drawable.ic_open_in_new,
                getString(R.string.group_unit_guru), getString(R.string.group_unit_guru_note));
        guru.getRoot().setBackground(null);
        tap(guru, this::openPropertyGuru);
    }

    private void choose(TargetUnit unit) {
        if (model.data().group.target == null) {
            use(unit);
            return;
        }
        new MaterialAlertDialogBuilder(requireContext()).setTitle(getString(R.string.group_unit_change_title, unit.name))
                .setMessage(R.string.group_unit_change_body).setNegativeButton(R.string.group_cancel, null)
                .setPositiveButton(R.string.group_unit_change_yes, (dialog, which) -> use(unit)).show();
    }

    private void use(TargetUnit unit) {
        model.save(GroupRules.target(model.data().group, unit), this::openGroup);
    }

    private void openPropertyGuru() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PROPERTY_GURU)));
        } catch (ActivityNotFoundException missing) {
            toast(getString(R.string.group_no_browser));
        }
    }
}
