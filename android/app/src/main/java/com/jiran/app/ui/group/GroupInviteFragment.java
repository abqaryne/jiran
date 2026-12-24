package com.jiran.app.ui.group;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.view.View;
import android.widget.LinearLayout;
import com.jiran.app.R;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.databinding.ItemGroupCodeBinding;
import com.jiran.app.databinding.ItemGroupRowBinding;
import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.domain.group.RentGroup;
import com.jiran.app.domain.group.RentGroup.Person;

/** E9.2 Invite to the group (Figma 211:3341): the 7-day code, or a Connection. */
public class GroupInviteFragment extends GroupScreenFragment {
    private static final long DAY_MS = 24L * 60 * 60 * 1000;

    @Override protected int title() { return R.string.group_invite; }

    @Override protected void render(GroupRepository.Loaded data) {
        RentGroup group = data.group;
        LinearLayout content = screen.groupContent;
        content.removeAllViews();
        ItemGroupCodeBinding code = ItemGroupCodeBinding.inflate(getLayoutInflater(), content, true);
        long now = System.currentTimeMillis();
        boolean expired = GroupRules.codeExpired(group, now);
        int days = (int) ((group.inviteExpiresAt - now + DAY_MS - 1) / DAY_MS);
        code.codeValue.setText(group.inviteCode);
        code.codeValid.setText(expired ? getString(R.string.group_code_old)
                : getResources().getQuantityString(R.plurals.group_code_valid, days, days));
        code.codeCopy.setEnabled(!expired);
        code.codeShare.setEnabled(!expired);
        code.codeCopy.setOnClickListener(button -> copy(group.inviteCode));
        code.codeShare.setOnClickListener(button -> startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND)
                .setType("text/plain").putExtra(Intent.EXTRA_TEXT,
                        getString(R.string.group_code_text, group.inviteCode)), null)));
        if (isCreator()) {
            ItemGroupRowBinding fresh = iconRow(content, R.drawable.ic_key, getString(R.string.group_code_new), "");
            fresh.getRoot().setBackground(null);
            tap(fresh, model::newCode);
        }
        text(content, getString(R.string.group_invite_connection), R.style.TextAppearance_Jiran_Label,
                R.dimen.spacing_16);
        if (data.connections.isEmpty()) {
            text(content, getString(R.string.group_invite_none), R.style.TextAppearance_Jiran_Meta, R.dimen.spacing_8);
        }
        for (Person person : data.connections) {
            ItemGroupRowBinding row = personRow(content, person.name, person.name,
                    getString(R.string.group_connected, person.study));
            if (data.invitedUids.contains(person.uid)) {
                row.rowBadge.setVisibility(View.VISIBLE);
                row.rowBadge.setIcon(R.drawable.ic_check);
                row.rowBadge.setText(R.string.group_invited);
            } else {
                row.rowAction.setVisibility(View.VISIBLE);
                row.rowAction.setText(R.string.group_invite_action);
                row.rowAction.setContentDescription(getString(R.string.group_invite_a11y, person.name));
                row.rowAction.setEnabled(!model.busy());
                row.rowAction.setOnClickListener(button -> model.invite(person.uid));
            }
        }
        text(content, getString(R.string.group_invite_note, group.maxMembers), R.style.TextAppearance_Jiran_Meta,
                R.dimen.spacing_16);
        primary(getString(R.string.group_done), true, this::openGroup);
    }

    private void copy(String code) {
        ClipboardManager clipboard = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.group_code_hint), code));
        // Android 13 and later show their own message.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) { toast(getString(R.string.group_code_copied)); }
    }
}
