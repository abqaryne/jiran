package com.jiran.app.ui.group;

import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import com.jiran.app.R;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.databinding.ItemGroupFieldBinding;
import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.ui.common.InfoBannerView;

/** E9.2 Join with a code (Figma 223:39) and Request sent (223:79). The server checks the code. */
public class GroupJoinFragment extends GroupScreenFragment {
    private LinearLayout form;
    private LinearLayout other;
    private ItemGroupFieldBinding code;

    @Override protected int title() { return R.string.group_join_title; }
    @Override protected boolean needsGroup() { return false; }

    @Override protected void build() {
        form = section();
        other = section();
        text(form, getString(R.string.group_join_heading), R.style.TextAppearance_Jiran_Headline, R.dimen.spacing_8);
        text(form, getString(R.string.group_join_body), R.style.TextAppearance_Jiran_Body, R.dimen.spacing_8)
                .setTextColor(requireContext().getColor(R.color.color_text_secondary));
        code = ItemGroupFieldBinding.inflate(getLayoutInflater(), form, true);
        code.getRoot().setHint(getString(R.string.group_code_hint));
        code.fieldInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        code.fieldInput.setFilters(new InputFilter[] {new InputFilter.AllCaps(), new InputFilter.LengthFilter(8)});
        text(form, getString(R.string.group_join_note), R.style.TextAppearance_Jiran_Meta, R.dimen.spacing_16);
    }

    private LinearLayout section() {
        LinearLayout section = new LinearLayout(requireContext());
        section.setOrientation(LinearLayout.VERTICAL);
        screen.groupContent.addView(section);
        return section;
    }

    @Override protected void showProblem(GroupRepository.Problem problem) {
        code.getRoot().setError(getString(problemText(problem)));
    }

    @Override protected void render(GroupRepository.Loaded data) {
        boolean asking = data.group == null && data.waitingFor == null;
        form.setVisibility(asking ? View.VISIBLE : View.GONE);
        other.removeAllViews();
        screen.groupSecondary.setVisibility(View.GONE);
        if (data.group != null) {
            banner(other, getString(R.string.group_already), InfoBannerView.Kind.INFO);
            primary(getString(R.string.group_card_open), true, this::openGroup);
        } else if (data.waitingFor != null) {
            ImageView icon = new ImageView(requireContext());
            icon.setImageResource(R.drawable.ic_schedule);
            icon.setBackgroundResource(R.drawable.bg_icon_circle);
            icon.setColorFilter(requireContext().getColor(R.color.color_text_primary));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            int pad = size(R.dimen.spacing_16);
            icon.setPadding(pad, pad, pad, pad);
            int box = size(R.dimen.avatar_large);
            other.addView(icon, new LinearLayout.LayoutParams(box, box));
            text(other, getString(R.string.group_sent_heading), R.style.TextAppearance_Jiran_Headline, R.dimen.spacing_16);
            text(other, getString(R.string.group_sent_body, data.waitingFor), R.style.TextAppearance_Jiran_Body,
                    R.dimen.spacing_8).setTextColor(requireContext().getColor(R.color.color_text_secondary));
            primary(getString(R.string.group_done), true, this::closeScreen);
            // Nobody tells the student about a refusal, so the wait must not lock this screen.
            secondary(getString(R.string.group_another_code), model::anotherCode);
        } else {
            primary(getString(R.string.group_join_submit), true, this::send);
        }
    }

    private void send() {
        String typed = GroupRules.code(String.valueOf(code.fieldInput.getText()));
        code.getRoot().setError(typed == null ? getString(R.string.group_code_short) : null);
        if (typed != null) { model.join(typed, null); }
    }
}
