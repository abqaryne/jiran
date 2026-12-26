package com.jiran.app.ui.unit;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.jiran.app.R;
import com.jiran.app.data.Household;
import com.jiran.app.databinding.FragmentHouseholdSettingsBinding;
import com.jiran.app.domain.balance.MoneyFormat;
import com.jiran.app.ui.common.JiranSnackbar;
import java.util.ArrayList;
import java.util.List;

/**
 * E7.3, Figma "Household · Settings": name, invite code and members, read-only for now, and Move out (E7.4,
 * {@link MoveOutSheet}). Shares the model of the Unit tab.
 */
public class HouseholdSettingsFragment extends Fragment {
    private FragmentHouseholdSettingsBinding binding;
    private UnitViewModel model;

    protected UnitDataSource createDataSource() { return new FirestoreUnitDataSource(); }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        model = new ViewModelProvider(requireActivity(), new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                return (T) new UnitViewModel(createDataSource());
            }
        }).get(UnitViewModel.class);
        if (model.household() == null) { model.load(); }
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        binding = FragmentHouseholdSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            target.setPadding(0, bars.top, 0, bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(view);
        binding.settingsBack.setOnClickListener(button -> NavHostFragment.findNavController(this).popBackStack());
        binding.settingsRenewCode.setOnClickListener(row -> model.renewInviteCode());
        binding.settingsLeave.setOnClickListener(row -> {
            if (!getChildFragmentManager().isStateSaved()
                    && getChildFragmentManager().findFragmentByTag(MoveOutSheet.TAG) == null) {
                new MoveOutSheet().show(getChildFragmentManager(), MoveOutSheet.TAG);
            }
        });
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
    }

    private void render() {
        if (model.state() != UnitViewModel.State.READY && model.state() != UnitViewModel.State.LOADING) {
            // The Unit tab shows the problem, or that there is no Household any more.
            NavHostFragment.findNavController(this).popBackStack(R.id.householdSettingsFragment, true);
            return;
        }
        Household household = model.household();
        if (household == null) { return; }
        String message = model.consumeStatusMessage();
        if (message != null) { JiranSnackbar.make(requireView(), message).show(); }
        binding.settingsLeave.setEnabled(!model.isSaving());
        binding.settingsRenewCode.setEnabled(!model.isSaving());
        binding.settingsName.setSubtitle(TextUtils.isEmpty(household.name) ? getString(R.string.unit_title)
                : household.name);
        boolean code = !TextUtils.isEmpty(household.inviteCode);
        binding.settingsCode.setSubtitle(code ? household.inviteCode : getString(R.string.household_settings_no_code));
        binding.settingsNote.setVisibility(code ? View.VISIBLE : View.GONE);
        List<String> names = new ArrayList<>();
        for (String uid : household.memberUids) { names.add(MoneyFormat.memberLabel(uid, model.currentUid())); }
        binding.settingsMembers.setSubtitle(TextUtils.join(", ", names));
        boolean active = !"closed".equals(household.status);
        binding.settingsRenewCode.setVisibility(active ? View.VISIBLE : View.GONE);
        binding.settingsLeave.setVisibility(active ? View.VISIBLE : View.GONE);
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
