package com.jiran.app.ui.group;

import android.view.View;
import android.widget.LinearLayout;
import androidx.appcompat.widget.PopupMenu;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.jiran.app.R;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.databinding.ItemGroupRowBinding;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.Member;
import com.jiran.app.domain.group.RentGroup.Status;
import com.jiran.app.domain.group.TargetUnit;
import com.jiran.app.ui.common.BadgeView;
import com.jiran.app.ui.common.InfoBannerView;
import com.jiran.app.ui.evaluate.UnitScreenFragment;

/** E9.2 Your group (Figma 39:748): Target Unit, members with their status, join requests and the next step. */
public class GroupFragment extends GroupScreenFragment {
    @Override protected int title() { return R.string.group_title; }

    @Override protected void build() {
        screen.groupMore.setOnClickListener(this::openMenu);
    }

    @Override protected void render(GroupRepository.Loaded data) {
        RentGroup group = data.group;
        boolean forming = group.status == Status.FORMING;
        LinearLayout content = screen.groupContent;
        content.removeAllViews();
        screen.groupMore.setVisibility(View.VISIBLE);
        if (!group.name.isEmpty()) {
            text(content, group.name, R.style.TextAppearance_Jiran_Section, R.dimen.spacing_4);
        }
        LinearLayout card = card(content);
        ItemGroupRowBinding target = iconRow(card, R.drawable.ic_apartment, group.target == null
                ? getString(R.string.group_target_none) : group.target.name, group.target == null
                ? getString(R.string.group_target_none_body) : GroupText.target(requireContext(), group.target));
        target.getRoot().setBackground(null);
        if (forming) {
            target.rowEndIcon.setVisibility(View.VISIBLE);
            tap(target, () -> open(R.id.groupUnitFragment));
        }
        if (group.target != null && group.target.source == TargetUnit.Source.EVALUATION) {
            addEvaluation(content, group.target.id);
        }
        header(content, group);
        for (Member member : group.members) { addMember(content, group, member); }
        if (!forming) {
            banner(content, data.myUid.equals(group.signerUid) ? getString(R.string.group_confirmed_you)
                    : getString(R.string.group_confirmed_body, name(group.member(group.signerUid))),
                    InfoBannerView.Kind.SUCCESS);
            banner(content, getString(R.string.group_host_note), InfoBannerView.Kind.INFO);
            screen.groupSecondary.setVisibility(View.GONE);
            primary(getString(R.string.group_start), true, this::askStart);
            return;
        }
        int spots = group.spotsLeft();
        ItemGroupRowBinding invite = iconRow(content, R.drawable.ic_person_add, getString(R.string.group_invite),
                spots == 0 ? getString(R.string.group_invite_full)
                        : getResources().getQuantityString(R.plurals.group_invite_detail, spots, spots));
        invite.getRoot().setBackground(null);
        if (spots > 0) {
            invite.rowEndIcon.setVisibility(View.VISIBLE);
            tap(invite, () -> open(R.id.groupInviteFragment));
        }
        if (group.target != null) {
            ItemGroupRowBinding ready = iconRow(content, R.drawable.ic_check, getString(R.string.group_before_sign),
                    getString(R.string.group_before_sign_detail));
            ready.getRoot().setBackground(null);
            ready.rowEndIcon.setVisibility(View.VISIBLE);
            tap(ready, () -> open(R.id.groupReadyFragment));
        }
        int requests = group.joinRequests.size();
        if (requests > 0 && isCreator()) {
            ItemGroupRowBinding row = iconRow(card(content), R.drawable.ic_group_add,
                    getResources().getQuantityString(R.plurals.group_requests_banner, requests, requests),
                    getString(R.string.group_requests_review));
            row.getRoot().setBackground(null);
            row.rowEndIcon.setVisibility(View.VISIBLE);
            tap(row, () -> open(R.id.groupRequestsFragment));
        }
        if (group.target == null) {
            primary(getString(R.string.group_pick_unit), true, () -> open(R.id.groupUnitFragment));
        } else {
            primary(getString(R.string.group_review_prices), true, () -> open(R.id.groupPricesFragment));
        }
        secondary(getString(R.string.compare_title), () -> open(R.id.compareFragment));
    }

    /** E9.1: every member may open the Evaluation while it is the Target Unit. */
    private void addEvaluation(LinearLayout content, String id) {
        ItemGroupRowBinding row = iconRow(content, R.drawable.ic_calculate, getString(R.string.group_evaluation),
                getString(R.string.group_evaluation_detail));
        row.getRoot().setBackground(null);
        row.rowEndIcon.setVisibility(View.VISIBLE);
        tap(row, () -> NavHostFragment.findNavController(this).navigate(R.id.evaluationFragment, UnitScreenFragment.args(id)));
    }

    private void header(LinearLayout content, RentGroup group) {
        LinearLayout header = new LinearLayout(requireContext());
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        content.addView(header, below(R.dimen.spacing_20));
        text(header, getString(R.string.group_members, group.members.size(), group.maxMembers),
                R.style.TextAppearance_Jiran_Label, R.dimen.spacing_4)
                .setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        int waiting = group.members.size() - group.countIn();
        BadgeView badge = new BadgeView(requireContext());
        badge.setStatus(waiting == 0 ? BadgeView.Status.SUCCESS : BadgeView.Status.WARNING);
        badge.setIcon(waiting == 0 ? R.drawable.ic_check : R.drawable.ic_schedule);
        badge.setText(group.status == Status.CONFIRMED ? getString(R.string.group_confirmed)
                : waiting == 0 ? getString(R.string.group_all_in) : getString(R.string.group_not_in, waiting));
        header.addView(badge);
    }

    private void addMember(LinearLayout content, RentGroup group, Member member) {
        String price = MoneyFormat.ringgit(member.priceSen);
        String detail = group.target == null ? member.person.study : member.note.isEmpty()
                ? getString(R.string.group_member_price, price)
                : getString(R.string.group_member_note, price, member.note);
        ItemGroupRowBinding row = personRow(content, name(member), group.target == null ? name(member)
                : getString(R.string.group_member_room, name(member), roomName(member.roomType)), detail);
        GroupText.badge(row.rowBadge, member.status);
    }

    private void openMenu(View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        if (isCreator() && model.data().group.status == Status.FORMING) {
            menu.getMenu().add(R.string.group_change_max).setOnMenuItemClickListener(item -> {
                askMax();
                return true;
            });
        }
        menu.getMenu().add(R.string.group_leave).setOnMenuItemClickListener(item -> {
            askLeave();
            return true;
        });
        menu.show();
    }

    /** Everyone already accepted the prices and the signer, so any member may start it. */
    private void askStart() {
        new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.group_start_title)
                .setMessage(R.string.group_start_body).setNegativeButton(R.string.group_cancel, null)
                .setPositiveButton(R.string.group_start, (dialog, which) -> model.startHousehold(this::openUnitTab))
                .show();
    }

    private void openUnitTab() {
        NavController navigation = NavHostFragment.findNavController(this);
        navigation.popBackStack();
        if (navigation.getCurrentDestination() == null
                || navigation.getCurrentDestination().getId() != R.id.unitFragment) {
            navigation.navigate(R.id.unitFragment);
        }
    }

    private void askMax() {
        RentGroup group = model.data().group;
        int lowest = GroupRules.lowestMax(group);
        CharSequence[] sizes = new CharSequence[GroupRules.MAX_SIZE - lowest + 1];
        for (int i = 0; i < sizes.length; i++) {
            sizes[i] = getResources().getQuantityString(R.plurals.group_people, lowest + i, lowest + i);
        }
        new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.group_change_max)
                .setSingleChoiceItems(sizes, group.maxMembers - lowest, (dialog, which) -> {
                    dialog.dismiss();
                    model.save(GroupRules.changeMax(model.data().group, lowest + which));
                }).setNegativeButton(R.string.group_cancel, null).show();
    }

    private void askLeave() {
        new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.group_leave_title)
                .setMessage(R.string.group_leave_body).setNegativeButton(R.string.group_cancel, null)
                .setPositiveButton(R.string.group_leave, (dialog, which) -> model.leave(this::closeScreen)).show();
    }
}
