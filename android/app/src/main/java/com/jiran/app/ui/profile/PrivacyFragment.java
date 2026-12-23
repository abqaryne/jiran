package com.jiran.app.ui.profile;

import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.jiran.app.R;
import com.jiran.app.data.FirestoreProfileRepository;
import com.jiran.app.data.ProfileRepository;
import com.jiran.app.databinding.FragmentPrivacyBinding;
import com.jiran.app.domain.profile.OwnProfile;
import com.jiran.app.domain.profile.StageView;
import com.jiran.app.domain.profile.StageView.Item;
import com.jiran.app.domain.profile.StageView.Stage;
import com.jiran.app.ui.common.JiranSnackbar;
import com.jiran.app.ui.common.ListRowView;

/**
 * E10.1 Privacy (FR1.3, Figma "Privacy" 41:959): what others see at each stage. Only the phone number has a switch,
 * because it is the only choice the Security Rules read; the other rows say what the Rules always do.
 */
public class PrivacyFragment extends Fragment {
    private FragmentPrivacyBinding binding;
    private ProfileViewModel model;

    protected ProfileRepository createRepository() { return new FirestoreProfileRepository(); }

    protected void closeScreen() { NavHostFragment.findNavController(this).popBackStack(); }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        model = new ViewModelProvider(this, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new ProfileViewModel(createRepository());
            }
        }).get(ProfileViewModel.class);
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = FragmentPrivacyBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            target.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(view);
        binding.privacyBack.setOnClickListener(button -> closeScreen());
        binding.privacyRetry.setOnClickListener(button -> model.load());
        binding.stageMatch.setOnClickListener(chip -> model.show(Stage.MATCH));
        binding.stageRequest.setOnClickListener(chip -> model.show(Stage.REQUEST));
        binding.stageConnection.setOnClickListener(chip -> model.show(Stage.CONNECTION));
        binding.stageHousehold.setOnClickListener(chip -> model.show(Stage.HOUSEHOLD));
        binding.phoneRow.icon.setImageResource(R.drawable.ic_call);
        binding.phoneRow.title.setText(R.string.privacy_share_phone);
        binding.phoneRow.toggle.setContentDescription(getString(R.string.privacy_share_phone));
        // The model decides what the switch shows, so a refused save puts it back.
        binding.phoneRow.toggle.setOnClickListener(toggle -> {
            if (model.profile().phone.isEmpty()) { askPhone(); }
            model.setPhoneShared(binding.phoneRow.toggle.isChecked());
        });
        binding.privacyPhoneEdit.setOnClickListener(button -> askPhone());
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
        model.load();
    }

    private void askPhone() {
        EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_PHONE);
        input.setHint(R.string.privacy_phone_hint);
        input.setText(model.profile().phone);
        input.setSelection(input.length());
        FrameLayout frame = new FrameLayout(requireContext());
        int margin = getResources().getDimensionPixelSize(R.dimen.spacing_24);
        frame.setPadding(margin, 0, margin, 0);
        frame.addView(input);
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.privacy_phone_dialog)
                .setMessage(R.string.privacy_phone_dialog_detail).setView(frame)
                .setNegativeButton(R.string.privacy_phone_cancel, null)
                .setPositiveButton(R.string.profile_edit_save, null).create();
        dialog.show();
        // Set after show, so a wrong number keeps the dialog open.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            if (model.savePhone(input.getText().toString())) {
                dialog.dismiss();
            } else {
                input.setError(getString(R.string.privacy_phone_invalid));
            }
        });
    }

    private void render() {
        if (binding == null) { return; }
        ProfileViewModel.State state = model.state();
        boolean ready = state == ProfileViewModel.State.READY;
        binding.privacyContent.setVisibility(ready ? View.VISIBLE : View.GONE);
        binding.privacyProgress.setVisibility(state == ProfileViewModel.State.LOADING ? View.VISIBLE : View.GONE);
        boolean failed = state == ProfileViewModel.State.ERROR || state == ProfileViewModel.State.AUTH;
        binding.privacyMessage.setVisibility(failed ? View.VISIBLE : View.GONE);
        binding.privacyRetry.setVisibility(state == ProfileViewModel.State.ERROR ? View.VISIBLE : View.GONE);
        if (failed) {
            binding.privacyMessage.setText(getString(state == ProfileViewModel.State.AUTH
                    ? R.string.profile_error_sign_in : R.string.own_profile_error));
        }
        if (!ready) { return; }
        if (model.takeSaveFailed()) {
            JiranSnackbar.make(binding.getRoot(), getString(R.string.privacy_save_failed)).show();
        }
        OwnProfile profile = model.profile();
        Stage stage = model.stage();
        binding.stageMatch.setChecked(stage == Stage.MATCH);
        binding.stageRequest.setChecked(stage == Stage.REQUEST);
        binding.stageConnection.setChecked(stage == Stage.CONNECTION);
        binding.stageHousehold.setChecked(stage == Stage.HOUSEHOLD);
        binding.privacyRows.removeAllViews();
        for (Item item : Item.values()) {
            boolean shown = StageView.shown(stage, item, profile);
            ListRowView row = new ListRowView(requireContext());
            row.setIcon(shown ? icon(item) : R.drawable.ic_visibility_off);
            row.setTitle(getString(title(item)));
            row.setSubtitle(detail(item, shown, stage, profile));
            row.setTrailing(getString(shown ? R.string.privacy_shown : R.string.privacy_hidden));
            binding.privacyRows.addView(row);
        }
        boolean hasPhone = !profile.phone.isEmpty();
        binding.phoneRow.toggle.setChecked(hasPhone && profile.phoneShared);
        binding.phoneRow.toggle.setEnabled(!model.saving());
        binding.phoneRow.subtitle.setText(hasPhone ? profile.phone : getString(R.string.privacy_phone_none));
        binding.privacyPhoneEdit.setText(hasPhone ? R.string.privacy_phone_change : R.string.privacy_phone_add);
        binding.privacyPhoneEdit.setEnabled(!model.saving());
    }

    private String detail(Item item, boolean shown, Stage stage, OwnProfile profile) {
        switch (item) {
            case INITIALS: return profile.initials;
            case STUDY: return ProfileText.study(requireContext(), profile);
            case TAGS: return profile.tags.isEmpty() ? getString(R.string.privacy_tags_none)
                    : String.join(", ", ProfileText.tags(requireContext(), profile));
            case FIRST_NAME: return shown ? profile.firstName() : getString(R.string.privacy_after_connection);
            case UNIT_ADDRESS: return getString(shown ? R.string.privacy_address_shown
                    : R.string.privacy_after_connection);
            case PHONE:
                if (shown) { return profile.phone; }
                return getString(profile.phone.isEmpty() ? R.string.privacy_phone_none
                        : stage == Stage.CONNECTION ? R.string.privacy_phone_off : R.string.privacy_after_connection);
            case BUDGET: return getString(R.string.privacy_budget_detail);
            default: return getString(R.string.privacy_photo_detail);
        }
    }

    private static int title(Item item) {
        switch (item) {
            case INITIALS: return R.string.privacy_initials;
            case STUDY: return R.string.privacy_study;
            case TAGS: return R.string.privacy_tags;
            case FIRST_NAME: return R.string.privacy_first_name;
            case UNIT_ADDRESS: return R.string.privacy_address;
            case PHONE: return R.string.profile_privacy_phone;
            case BUDGET: return R.string.profile_privacy_budget;
            default: return R.string.profile_privacy_photo;
        }
    }

    private static int icon(Item item) {
        switch (item) {
            case STUDY: return R.drawable.ic_school;
            case TAGS: return R.drawable.ic_star;
            case FIRST_NAME: return R.drawable.ic_face;
            case UNIT_ADDRESS: return R.drawable.ic_location_on;
            case PHONE: return R.drawable.ic_call;
            default: return R.drawable.ic_person;
        }
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
