package com.jiran.app.ui.profile;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.jiran.app.data.ProfileRepository;
import com.jiran.app.domain.profile.OwnProfile;
import com.jiran.app.domain.profile.PhoneNumber;
import com.jiran.app.domain.profile.StageView;

/** E10.1: state of the Profile and Privacy screens. */
public final class ProfileViewModel extends ViewModel {
    public enum State { LOADING, READY, ERROR, AUTH }

    private final ProfileRepository repository;
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private State state = State.LOADING;
    private OwnProfile profile;
    private StageView.Stage stage = StageView.Stage.MATCH;
    private boolean saving;
    private boolean saveFailed;

    public ProfileViewModel(ProfileRepository repository) { this.repository = repository; }

    public LiveData<Integer> changes() { return changes; }
    public State state() { return state; }
    public OwnProfile profile() { return profile; }
    public StageView.Stage stage() { return stage; }
    public boolean saving() { return saving; }

    /** True once after a failed save, so the message shows once. */
    public boolean takeSaveFailed() {
        boolean value = saveFailed;
        saveFailed = false;
        return value;
    }

    /** Also runs when the screen comes back from Edit; an already shown profile stays visible meanwhile. */
    public void load() {
        if (saving) { return; }
        if (profile == null) {
            state = State.LOADING;
            changed();
        }
        repository.loadOwn(new ProfileRepository.OwnCallback() {
            @Override public void onLoaded(OwnProfile value) {
                if (saving) { return; }
                profile = value;
                state = State.READY;
                changed();
            }

            @Override public void onError(ProfileRepository.Problem problem) {
                if (problem == ProfileRepository.Problem.SIGN_IN_REQUIRED) {
                    state = State.AUTH;
                } else if (profile == null) {
                    state = State.ERROR;
                }
                changed();
            }
        });
    }

    public void show(StageView.Stage next) {
        if (stage != next) {
            stage = next;
            changed();
        }
    }

    /** Applies at once and goes back if the server refuses, so the switch never claims what is not saved. */
    public void setPhoneShared(boolean shared) {
        if (profile == null || saving || profile.phoneShared == shared) { return; }
        if (shared && profile.phone.isEmpty()) {
            changed();
            return;
        }
        OwnProfile before = profile;
        profile = profile.withPhoneShared(shared);
        begin();
        repository.savePhoneShared(shared, result(before));
    }

    /** Returns false without saving when the number is not valid. */
    public boolean savePhone(String typed) {
        String number = PhoneNumber.clean(typed);
        if (number == null || profile == null || saving) { return false; }
        OwnProfile before = profile;
        profile = profile.withPhone(number);
        begin();
        repository.savePhone(number, result(before));
        return true;
    }

    private void begin() {
        saving = true;
        changed();
    }

    private ProfileRepository.Callback result(OwnProfile before) {
        return new ProfileRepository.Callback() {
            @Override public void onSaved() {
                saving = false;
                changed();
            }

            @Override public void onError(ProfileRepository.Problem problem) {
                saving = false;
                saveFailed = true;
                profile = before;
                changed();
            }
        };
    }

    private void changed() { changes.setValue(changes.getValue() + 1); }
}
