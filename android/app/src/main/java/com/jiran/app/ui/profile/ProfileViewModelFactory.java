package com.jiran.app.ui.profile;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import com.jiran.app.data.FirestoreProfileRepository;
import com.jiran.app.data.ProfileRepository;

/** Builds the profile setup view model, with the real Firestore repository unless another one is given. */
final class ProfileViewModelFactory implements ViewModelProvider.Factory {
    private final ProfileRepository repository;

    ProfileViewModelFactory() { this(new FirestoreProfileRepository()); }

    ProfileViewModelFactory(ProfileRepository repository) { this.repository = repository; }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
        if (modelClass.isAssignableFrom(ProfileSetupViewModel.class)) {
            return (T) new ProfileSetupViewModel(repository);
        }
        throw new IllegalArgumentException("Unknown view model " + modelClass.getName());
    }
}
