package com.jiran.app.ui.group;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import com.jiran.app.R;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.databinding.ItemGroupRowBinding;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.Member;
import com.jiran.app.ui.common.InfoBannerView;

/** E9.2 Who signs? (Figma 39:1286): the signer becomes the Host. The creator is picked until the Group changes it. */
public class GroupHostFragment extends GroupScreenFragment {
    private static final String PICKED = "picked";
    private String picked;

    @Override protected int title() { return R.string.group_host_title; }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) { picked = state.getString(PICKED); }
    }

    @Override public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(PICKED, picked);
    }

    @Override protected void render(GroupRepository.Loaded data) {
        RentGroup group = data.group;
        if (picked == null || group.member(picked) == null) {
            picked = group.signerUid != null ? group.signerUid
                    : group.member(group.createdByUid) != null ? group.createdByUid : group.members.get(0).person.uid;
        }
        boolean ready = GroupRules.canConfirm(group);
        LinearLayout content = screen.groupContent;
        content.removeAllViews();
        text(content, getString(ready ? R.string.group_host_heading : R.string.group_host_early),
                R.style.TextAppearance_Jiran_Headline, R.dimen.spacing_8);
        text(content, getString(R.string.group_host_body), R.style.TextAppearance_Jiran_Body, R.dimen.spacing_8)
                .setTextColor(requireContext().getColor(R.color.color_text_secondary));
        for (Member member : group.members) {
            boolean chosen = member.person.uid.equals(picked);
            ItemGroupRowBinding row = personRow(content, name(member), name(member), group.target == null ? ""
                    : getString(R.string.group_host_room, roomName(member.roomType),
                            MoneyFormat.ringgit(member.priceSen)));
            row.rowEndIcon.setVisibility(View.VISIBLE);
            row.rowEndIcon.setImageResource(chosen ? R.drawable.ic_radio_button_checked
                    : R.drawable.ic_radio_button_unchecked);
            row.rowEndIcon.setColorFilter(requireContext().getColor(chosen ? R.color.color_brand_primary
                    : R.color.color_text_secondary));
            row.getRoot().setSelected(chosen);
            tap(row, () -> {
                picked = member.person.uid;
                render(model.data());
            });
        }
        banner(content, getString(R.string.group_host_note), InfoBannerView.Kind.INFO);
        primary(getString(ready ? R.string.group_confirm : R.string.group_host_save), true, () -> {
            if (GroupRules.canConfirm(model.data().group)) {
                model.save(GroupRules.confirm(model.data().group, picked), this::openGroup);
                return;
            }
            RentGroup next = model.data().group.copy();
            next.signerUid = picked;
            model.save(next, this::closeScreen);
        });
    }
}
