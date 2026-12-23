package com.jiran.app.ui.group;

import android.text.InputType;
import android.widget.LinearLayout;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.jiran.app.R;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.databinding.ItemGroupChipBinding;
import com.jiran.app.databinding.ItemGroupFieldBinding;
import com.jiran.app.databinding.ItemGroupRowBinding;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.Member;
import com.jiran.app.domain.group.RentGroup.SplitOption;
import com.jiran.app.domain.profile.Ringgit;
import com.jiran.app.ui.common.InfoBannerView;
import java.util.ArrayList;
import java.util.List;

/** E9.2 Room prices (Figma 39:1103): one tap per split option, own amounts, and accepting an exact total. */
public class GroupPricesFragment extends GroupScreenFragment {
    @Override protected int title() { return R.string.group_prices_title; }

    @Override protected void render(GroupRepository.Loaded data) {
        RentGroup group = data.group;
        LinearLayout content = screen.groupContent;
        content.removeAllViews();
        if (group.target == null) {
            banner(content, getString(R.string.group_target_none_body), InfoBannerView.Kind.INFO);
            primary(getString(R.string.group_pick_unit), true, () -> open(R.id.groupUnitFragment));
            return;
        }
        ChipGroup options = new ChipGroup(requireContext());
        content.addView(options);
        chip(options, R.string.group_split_equal, SplitOption.EQUAL, group);
        chip(options, R.string.group_split_type, SplitOption.ROOM_TYPE, group);
        chip(options, R.string.group_split_custom, SplitOption.CUSTOM, group);
        String rent = MoneyFormat.ringgit(group.target.rentSen);
        String equal = MoneyFormat.ringgit(group.target.rentSen / group.members.size());
        text(content, group.splitOption == SplitOption.EQUAL ? getString(R.string.group_split_equal_note)
                : group.splitOption == SplitOption.CUSTOM ? getString(R.string.group_split_custom_note, rent)
                : getString(R.string.group_split_type_note, equal), R.style.TextAppearance_Jiran_Meta, R.dimen.spacing_8);
        for (Member member : group.members) {
            ItemGroupRowBinding row = personRow(content, name(member),
                    getString(R.string.group_member_room, name(member), roomName(member.roomType)),
                    getString(member.accepted ? R.string.group_accepted : member.status
                            == RentGroup.MemberStatus.NEEDS_CHANGES ? R.string.group_status_changes
                            : R.string.group_not_accepted));
            row.rowAmount.setText(MoneyFormat.ringgit(member.priceSen));
            row.rowAmount.setVisibility(android.view.View.VISIBLE);
            tap(row, () -> askPrice(member));
        }
        long missing = GroupRules.missingSen(group);
        ItemGroupRowBinding total = row(card(content), missing == 0 ? getString(R.string.group_total_ok) : missing > 0
                ? getString(R.string.group_total_short, MoneyFormat.ringgit(missing))
                : getString(R.string.group_total_over, MoneyFormat.ringgit(-missing)), "");
        total.getRoot().setBackground(null);
        total.rowTexts.setPadding(0, 0, 0, 0);
        total.rowBadge.setVisibility(android.view.View.VISIBLE);
        total.rowBadge.setStatus(missing == 0 ? com.jiran.app.ui.common.BadgeView.Status.SUCCESS
                : com.jiran.app.ui.common.BadgeView.Status.DANGER);
        total.rowBadge.setIcon(missing == 0 ? R.drawable.ic_check : R.drawable.ic_error);
        total.rowBadge.setText(rent);
        if (group.members.size() > group.target.roomTypes.size()) {
            int rooms = group.target.roomTypes.size();
            banner(content, getResources().getQuantityString(R.plurals.group_sharing, rooms, rooms),
                    InfoBannerView.Kind.INFO);
        }
        banner(content, getString(R.string.group_reset_note), InfoBannerView.Kind.WARNING);
        boolean accepted = group.member(data.myUid).accepted;
        primary(getString(accepted ? R.string.group_before_sign : R.string.group_accept_split), missing == 0, () -> {
            if (accepted) {
                open(R.id.groupReadyFragment);
                return;
            }
            model.save(GroupRules.accept(model.data().group, data.myUid), () -> open(R.id.groupReadyFragment));
        });
    }

    private void chip(ChipGroup parent, int label, SplitOption option, RentGroup group) {
        Chip chip = ItemGroupChipBinding.inflate(getLayoutInflater(), parent, false).getRoot();
        chip.setText(label);
        chip.setChecked(group.splitOption == option);
        chip.setOnClickListener(view -> {
            // Tapping the selected chip would clear it, so keep what the Group has.
            chip.setChecked(true);
            model.save(GroupRules.split(model.data().group, option));
        });
        parent.addView(chip);
    }

    private void askPrice(Member member) {
        RentGroup group = model.data().group;
        boolean mine = member.person.uid.equals(model.data().myUid);
        ItemGroupFieldBinding field = ItemGroupFieldBinding.inflate(getLayoutInflater());
        field.getRoot().setHint(getString(R.string.group_price_hint));
        field.fieldInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        field.fieldInput.setText(Ringgit.toInput(member.priceSen));
        LinearLayout frame = new LinearLayout(requireContext());
        frame.setPadding(size(R.dimen.spacing_24), 0, size(R.dimen.spacing_24), 0);
        frame.addView(field.getRoot(), below(R.dimen.spacing_8));
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(mine ? getString(R.string.group_price_mine)
                        : getString(R.string.group_price_dialog, name(member)))
                .setView(frame).setNegativeButton(R.string.group_cancel, null)
                .setPositiveButton(R.string.group_save, null);
        if (mine && group.members.size() > 1) {
            builder.setNeutralButton(R.string.group_swap, (dialog, which) -> askSwap());
        }
        AlertDialog dialog = builder.create();
        dialog.show();
        // Set after show, so a wrong amount keeps the dialog open.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            Long price = Ringgit.toSen(String.valueOf(field.fieldInput.getText()));
            if (price == null || price > group.target.rentSen) {
                field.getRoot().setError(getString(R.string.group_price_wrong, MoneyFormat.ringgit(group.target.rentSen)));
                return;
            }
            dialog.dismiss();
            model.save(GroupRules.customPrice(model.data().group, member.person.uid, price));
        });
    }

    private void askSwap() {
        List<Member> others = new ArrayList<>();
        List<CharSequence> labels = new ArrayList<>();
        for (Member member : model.data().group.members) {
            if (member.person.uid.equals(model.data().myUid)) { continue; }
            others.add(member);
            labels.add(getString(R.string.group_member_room, name(member), roomName(member.roomType)));
        }
        new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.group_swap_title)
                .setItems(labels.toArray(new CharSequence[0]), (dialog, which) -> model.save(GroupRules.swapRooms(
                        model.data().group, model.data().myUid, others.get(which).person.uid)))
                .setNegativeButton(R.string.group_cancel, null).show();
    }
}
