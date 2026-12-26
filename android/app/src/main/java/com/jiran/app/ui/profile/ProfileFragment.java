package com.jiran.app.ui.profile;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import com.google.android.material.chip.Chip;
import com.jiran.app.R;
import com.jiran.app.data.FirebaseAccountService;
import com.jiran.app.data.FirestoreNotificationsRepository;
import com.jiran.app.data.FirestoreProfileRepository;
import com.jiran.app.data.NotificationTokenCleanup;
import com.jiran.app.data.ProfileRepository;
import com.jiran.app.databinding.FragmentProfileBinding;
import com.jiran.app.domain.profile.OwnProfile;
import com.jiran.app.ui.auth.LauncherActivity;
import com.jiran.app.ui.contract.ContractCheckEntry;
import com.jiran.app.ui.unit.ChoreMessagingService;

/** E10.1 Profile (FR1.3, Figma "Profile" 41:882): the student's own details, the settings rows and Log out. */
public class ProfileFragment extends Fragment {
    private static final long LOG_OUT_LIMIT_MS = 3000;
    private FragmentProfileBinding binding;
    private ProfileViewModel model;

    protected ProfileRepository createRepository() { return new FirestoreProfileRepository(); }

    protected void closeScreen() { NavHostFragment.findNavController(this).popBackStack(); }

    protected void open(int destination) { NavHostFragment.findNavController(this).navigate(destination); }

    protected void openEdit() {
        startActivity(new Intent(requireContext(), ProfileSetupActivity.class)
                .putExtra(ProfileSetupActivity.EXTRA_EDIT, true));
    }

    protected void logOut() {
        binding.ownLogOut.setEnabled(false);
        // The student may leave this screen while the token is removed, so do not depend on the fragment.
        Context app = requireContext().getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        new NotificationTokenCleanup(new FirestoreNotificationsRepository(), new FirebaseAccountService(),
                signOut -> main.postDelayed(signOut, LOG_OUT_LIMIT_MS))
                .signOutThisDevice(ChoreMessagingService::currentToken, () -> {
                    // Start again from the front door and drop every screen of the signed-in session.
                    Intent restart = new Intent(app, LauncherActivity.class);
                    restart.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    app.startActivity(restart);
                });
    }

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
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            target.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(view);
        binding.ownBack.setOnClickListener(button -> closeScreen());
        binding.ownEdit.setOnClickListener(button -> openEdit());
        binding.ownRetry.setOnClickListener(button -> model.load());
        binding.ownLogOut.setOnClickListener(button -> logOut());
        binding.ownSavedRooms.setOnClickListener(row -> open(R.id.savedRoomsFragment));
        binding.ownListing.setOnClickListener(row -> open(R.id.myListingFragment));
        binding.ownNotifications.setOnClickListener(row -> open(R.id.notificationsFragment));
        binding.ownPrivacy.setOnClickListener(row -> open(R.id.privacyFragment));
        binding.ownContract.setOnClickListener(row ->
                ContractCheckEntry.openFromProfile(NavHostFragment.findNavController(this)));
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
    }

    @Override public void onStart() {
        super.onStart();
        model.load();
    }

    private void render() {
        if (binding == null) { return; }
        ProfileViewModel.State state = model.state();
        boolean ready = state == ProfileViewModel.State.READY;
        binding.ownContent.setVisibility(ready ? View.VISIBLE : View.GONE);
        binding.ownEdit.setVisibility(ready ? View.VISIBLE : View.INVISIBLE);
        binding.ownProgress.setVisibility(state == ProfileViewModel.State.LOADING ? View.VISIBLE : View.GONE);
        boolean failed = state == ProfileViewModel.State.ERROR || state == ProfileViewModel.State.AUTH;
        binding.ownMessage.setVisibility(failed ? View.VISIBLE : View.GONE);
        binding.ownRetry.setVisibility(state == ProfileViewModel.State.ERROR ? View.VISIBLE : View.GONE);
        if (failed) {
            binding.ownMessage.setText(getString(state == ProfileViewModel.State.AUTH
                    ? R.string.profile_error_sign_in : R.string.own_profile_error));
        }
        if (!ready) { return; }
        OwnProfile profile = model.profile();
        String name = profile.fullName.isEmpty() ? profile.initials : profile.fullName;
        binding.ownAvatar.setInitial(name);
        binding.ownName.setText(name);
        binding.ownStudy.setText(getString(R.string.own_profile_study, ProfileText.study(requireContext(), profile)));
        binding.ownTags.removeAllViews();
        for (String tag : ProfileText.tags(requireContext(), profile)) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_profile_chip, binding.ownTags, false);
            chip.setText(tag);
            chip.setCheckable(false);
            chip.setClickable(false);
            binding.ownTags.addView(chip);
        }
        binding.ownTags.setVisibility(profile.tags.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
