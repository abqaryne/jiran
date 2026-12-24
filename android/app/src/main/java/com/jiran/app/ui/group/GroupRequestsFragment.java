package com.jiran.app.ui.group;

import android.view.View;
import android.widget.LinearLayout;
import com.jiran.app.R;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.databinding.ItemGroupRowBinding;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.Person;
import com.jiran.app.ui.common.EmptyStateView;
import com.jiran.app.ui.common.InfoBannerView;

/** E9.2 Join requests (Figma 222:3374): only the creator answers, and a full Group cannot accept. */
public class GroupRequestsFragment extends GroupScreenFragment {
    @Override protected int title() { return R.string.group_requests_title; }

    @Override protected void render(GroupRepository.Loaded data) {
        RentGroup group = data.group;
        LinearLayout content = screen.groupContent;
        content.removeAllViews();
        primary(getString(R.string.group_done), true, this::closeScreen);
        if (!isCreator()) {
            banner(content, getString(R.string.group_requests_creator), InfoBannerView.Kind.INFO);
            return;
        }
        if (group.joinRequests.isEmpty()) {
            EmptyStateView empty = new EmptyStateView(requireContext(), null);
            empty.setIcon(R.drawable.ic_group_add);
            empty.setTitle(getString(R.string.group_requests_empty));
            empty.setMessage(getString(R.string.group_requests_empty_body));
            content.addView(empty, below(R.dimen.spacing_16));
            return;
        }
        text(content, getString(R.string.group_requests_heading), R.style.TextAppearance_Jiran_Label, R.dimen.spacing_4);
        int spots = group.spotsLeft();
        for (Person person : group.joinRequests) {
            ItemGroupRowBinding row = personRow(content, person.name, person.name, person.study);
            row.rowDecline.setVisibility(View.VISIBLE);
            row.rowDecline.setEnabled(!model.busy());
            row.rowDecline.setContentDescription(getString(R.string.group_decline_a11y, person.name));
            row.rowDecline.setOnClickListener(button -> model.answer(person.uid, false));
            row.rowAction.setVisibility(View.VISIBLE);
            row.rowAction.setEnabled(spots > 0 && !model.busy());
            row.rowAction.setText(R.string.group_accept);
            row.rowAction.setContentDescription(getString(R.string.group_accept_a11y, person.name));
            row.rowAction.setOnClickListener(button -> model.answer(person.uid, true));
        }
        text(content, spots == 0 ? getString(R.string.group_list_full_body)
                : getResources().getQuantityString(R.plurals.group_requests_note, spots, spots),
                R.style.TextAppearance_Jiran_Meta, R.dimen.spacing_16);
    }
}
