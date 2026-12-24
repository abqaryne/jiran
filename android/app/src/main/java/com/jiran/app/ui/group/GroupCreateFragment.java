package com.jiran.app.ui.group;

import android.text.InputFilter;
import android.text.InputType;
import com.google.android.material.textfield.TextInputLayout;
import com.jiran.app.R;
import com.jiran.app.data.GroupRepository;
import com.jiran.app.databinding.ItemGroupFieldBinding;
import com.jiran.app.databinding.ItemGroupStepperBinding;
import com.jiran.app.domain.group.GroupRules;
import com.jiran.app.ui.common.InfoBannerView;

/** E9.2 Create a group (Figma 222:3313): an optional name and the maximum number of members. */
public class GroupCreateFragment extends GroupScreenFragment {
    private static final String MAX = "max";
    private ItemGroupFieldBinding name;
    private ItemGroupStepperBinding stepper;
    private int max = GroupRules.DEFAULT_SIZE;

    @Override protected int title() { return R.string.group_create_title; }
    @Override protected boolean needsGroup() { return false; }

    @Override public void onCreate(android.os.Bundle state) {
        super.onCreate(state);
        if (state != null) { max = state.getInt(MAX, max); }
    }

    @Override public void onSaveInstanceState(android.os.Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt(MAX, max);
    }

    @Override protected void build() {
        text(screen.groupContent, getString(R.string.group_create_heading), R.style.TextAppearance_Jiran_Headline,
                R.dimen.spacing_8);
        text(screen.groupContent, getString(R.string.group_create_body), R.style.TextAppearance_Jiran_Body,
                R.dimen.spacing_8).setTextColor(requireContext().getColor(R.color.color_text_secondary));
        name = ItemGroupFieldBinding.inflate(getLayoutInflater(), screen.groupContent, true);
        TextInputLayout layout = name.getRoot();
        layout.setHint(getString(R.string.group_name_hint));
        name.fieldInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        name.fieldInput.setFilters(new InputFilter[] {new InputFilter.LengthFilter(GroupRules.NAME_LIMIT)});
        stepper = ItemGroupStepperBinding.inflate(getLayoutInflater(), card(screen.groupContent), true);
        stepper.stepperTitle.setText(R.string.group_max);
        stepper.stepperDetail.setText(R.string.group_max_detail);
        stepper.stepperDetail.setVisibility(android.view.View.VISIBLE);
        stepper.stepperMinus.setContentDescription(getString(R.string.group_max_less));
        stepper.stepperPlus.setContentDescription(getString(R.string.group_max_more));
        stepper.stepperMinus.setOnClickListener(button -> change(-1));
        stepper.stepperPlus.setOnClickListener(button -> change(1));
        text(screen.groupContent, getString(R.string.group_max_note), R.style.TextAppearance_Jiran_Meta,
                R.dimen.spacing_16);
    }

    private void change(int by) {
        max = Math.max(GroupRules.MIN_SIZE, Math.min(GroupRules.MAX_SIZE, max + by));
        render(model.data());
    }

    @Override protected void render(GroupRepository.Loaded data) {
        if (data.group != null && !model.busy()) {
            screen.groupContent.removeAllViews();
            banner(screen.groupContent, getString(R.string.group_already), InfoBannerView.Kind.INFO);
            primary(getString(R.string.group_card_open), true, this::openGroup);
            return;
        }
        stepper.stepperValue.setText(String.valueOf(max));
        stepper.stepperMinus.setEnabled(max > GroupRules.MIN_SIZE);
        stepper.stepperPlus.setEnabled(max < GroupRules.MAX_SIZE);
        primary(getString(R.string.group_create_submit), true,
                () -> model.create(String.valueOf(name.fieldInput.getText()), max, () -> {
                    // Back from Invite goes to the new Group, not to this form.
                    openGroup();
                    open(R.id.groupInviteFragment);
                }));
    }
}
