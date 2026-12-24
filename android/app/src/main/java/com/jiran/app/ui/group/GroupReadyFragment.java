package com.jiran.app.ui.group;

import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.LinearLayout;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.jiran.app.R;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.databinding.ItemGroupChipBinding;
import com.jiran.app.databinding.ItemGroupFieldBinding;
import com.jiran.app.databinding.ItemGroupRowBinding;
import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.Member;
import com.jiran.app.domain.group.RentGroup.MemberStatus;

/** E9.2 Before you sign (Figma 39:1153): own status with a note, the checklist (a reminder) and who is in. */
public class GroupReadyFragment extends GroupScreenFragment {
    private ChipGroup statuses;
    private ItemGroupFieldBinding note;
    private LinearLayout rest;
    private boolean noteShown;

    @Override protected int title() { return R.string.group_before_sign; }

    @Override protected void build() {
        noteShown = false;
        LinearLayout content = screen.groupContent;
        text(content, getString(R.string.group_your_status), R.style.TextAppearance_Jiran_Label, R.dimen.spacing_4);
        statuses = new ChipGroup(requireContext());
        content.addView(statuses, below(R.dimen.spacing_8));
        note = ItemGroupFieldBinding.inflate(getLayoutInflater(), content, true);
        note.getRoot().setHint(getString(R.string.group_note_hint));
        note.fieldInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        note.fieldInput.setFilters(new InputFilter[] {new InputFilter.LengthFilter(GroupRules.NOTE_LIMIT)});
        note.fieldInput.setOnFocusChangeListener((view, focused) -> {
            if (!focused && screen != null && model.data() != null) { saveStatus(me().status); }
        });
        rest = new LinearLayout(requireContext());
        rest.setOrientation(LinearLayout.VERTICAL);
        content.addView(rest);
    }

    private Member me() { return model.data().group.member(model.data().myUid); }

    private void saveStatus(MemberStatus status) {
        String text = String.valueOf(note.fieldInput.getText()).trim();
        if (status == me().status && text.equals(me().note)) { return; }
        model.save(GroupRules.status(model.data().group, model.data().myUid, status, text));
    }

    @Override protected void render(GroupRepository.Loaded data) {
        RentGroup group = data.group;
        if (!noteShown) {
            noteShown = true;
            note.fieldInput.setText(me().note);
        }
        statuses.removeAllViews();
        chip(R.string.group_status_in, MemberStatus.IN);
        chip(R.string.group_status_not_sure, MemberStatus.NOT_SURE);
        chip(R.string.group_status_changes, MemberStatus.NEEDS_CHANGES);
        rest.removeAllViews();
        text(rest, getString(R.string.group_checklist), R.style.TextAppearance_Jiran_Label, R.dimen.spacing_20);
        text(rest, getString(R.string.group_checklist_note), R.style.TextAppearance_Jiran_Meta, R.dimen.spacing_4);
        check(group.contractChecked, R.string.group_check_contract, getString(R.string.group_check_contract_body), () -> {
            RentGroup next = model.data().group.copy();
            next.contractChecked = !next.contractChecked;
            model.save(next);
        });
        check(group.depositDiscussed, R.string.group_check_deposit, getString(R.string.group_check_deposit_body), () -> {
            RentGroup next = model.data().group.copy();
            next.depositDiscussed = !next.depositDiscussed;
            model.save(next);
        });
        check(group.signerUid != null, R.string.group_check_signer, group.signerUid == null
                ? getString(R.string.group_check_signer_body)
                : data.myUid.equals(group.signerUid) ? getString(R.string.group_check_signer_you) : getString(R.string.group_check_signer_who,
                        name(group.member(group.signerUid))), () -> open(R.id.groupHostFragment));
        text(rest, getString(R.string.group_section), R.style.TextAppearance_Jiran_Label, R.dimen.spacing_20);
        for (Member member : group.members) {
            GroupText.badge(personRow(rest, name(member), name(member), member.note).rowBadge, member.status);
        }
        footer(group);
    }

    private void footer(RentGroup group) {
        Member waiting = GroupRules.waitingFor(group);
        if (GroupRules.canConfirm(group)) {
            primary(getString(R.string.group_choose_host), true, () -> open(R.id.groupHostFragment));
        } else if (!me().accepted) {
            primary(getString(R.string.group_waiting_you), true, () -> open(R.id.groupPricesFragment));
        } else if (me().status != MemberStatus.IN) {
            primary(getString(R.string.group_say_in), true, () -> saveStatus(MemberStatus.IN));
        } else {
            primary(waiting == null ? getString(R.string.group_waiting_people)
                    : getString(R.string.group_waiting, name(waiting)), false, () -> { });
        }
    }

    private void chip(int label, MemberStatus status) {
        Chip chip = ItemGroupChipBinding.inflate(getLayoutInflater(), statuses, false).getRoot();
        chip.setText(label);
        chip.setChecked(me().status == status);
        chip.setOnClickListener(view -> {
            chip.setChecked(true);
            saveStatus(status);
        });
        statuses.addView(chip);
    }

    private void check(boolean done, int title, String detail, Runnable action) {
        ItemGroupRowBinding row = row(rest, getString(title), detail);
        row.rowIcon.setVisibility(View.VISIBLE);
        row.rowIcon.setBackground(null);
        row.rowIcon.setImageResource(done ? R.drawable.ic_check_box : R.drawable.ic_check_box_outline_blank);
        androidx.core.view.ViewCompat.setAccessibilityDelegate(row.getRoot(),
                new androidx.core.view.AccessibilityDelegateCompat() {
                    @Override public void onInitializeAccessibilityNodeInfo(View host,
                            androidx.core.view.accessibility.AccessibilityNodeInfoCompat info) {
                        super.onInitializeAccessibilityNodeInfo(host, info);
                        info.setCheckable(true);
                        info.setChecked(done);
                    }
                });
        tap(row, action);
    }
}
