package com.jiran.app.ui.profile;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.ProfileRepository.Problem;
import com.jiran.app.domain.profile.OwnProfile;
import java.util.Collections;
import java.util.Map;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public final class ProfileViewModelTest {
    @Rule public InstantTaskExecutorRule instant = new InstantTaskExecutorRule();
    private final FakeProfileRepository fake = new FakeProfileRepository();
    private ProfileViewModel model;

    @Before public void setUp() {
        model = new ProfileViewModel(fake);
        model.load();
    }

    private static OwnProfile profile(String phone, boolean shared) {
        return OwnProfile.fromFields(Map.of("initials", "M.L.", "gender", "female", "faculty", "fsktm", "year", 2L),
                Map.of("fullName", "Mei Ling Tan", "privacy", Map.of("showPhoneToConnections", shared)),
                Collections.singletonMap("phoneNumber", phone));
    }

    @Test public void aRefusedSwitchGoesBackAndSaysSoOnce() {
        fake.ownCallback.onLoaded(profile("0123456789", true));
        model.setPhoneShared(false);
        assertFalse(model.profile().phoneShared);
        assertTrue(model.saving());
        fake.pending.onError(Problem.NETWORK);
        assertTrue(model.profile().phoneShared);
        assertTrue(model.takeSaveFailed());
        assertFalse(model.takeSaveFailed());
    }

    @Test public void sharingNeedsANumberFirst() {
        fake.ownCallback.onLoaded(profile("", false));
        model.setPhoneShared(true);
        assertFalse(model.profile().phoneShared);
        assertFalse(model.savePhone("12"));
        assertTrue(model.savePhone("012-345 6789"));
        fake.pending.onSaved();
        model.setPhoneShared(true);
        assertEquals(java.util.Arrays.asList("loadOwn", "savePhone 0123456789", "savePhoneShared true"), fake.calls);
    }

    @Test public void aFailedReloadKeepsTheProfileButAnEndedSessionDoesNot() {
        fake.ownCallback.onError(Problem.NETWORK);
        assertEquals(ProfileViewModel.State.ERROR, model.state());
        model.load();
        fake.ownCallback.onLoaded(profile("", false));
        model.load();
        assertEquals(ProfileViewModel.State.READY, model.state());
        fake.ownCallback.onError(Problem.NETWORK);
        assertEquals(ProfileViewModel.State.READY, model.state());
        model.load();
        fake.ownCallback.onError(Problem.SIGN_IN_REQUIRED);
        assertEquals(ProfileViewModel.State.AUTH, model.state());
    }

    @Test public void editingUsesTwoFilledStepsAndNeverThePrivacyStep() {
        fake.name = "Mei";
        ProfileSetupViewModel edit = new ProfileSetupViewModel(fake);
        edit.startEditing();
        fake.ownCallback.onLoaded(profile("", false));
        assertEquals("Mei Ling Tan", edit.signUpName());
        edit.submitBasics("Mei Ling Tan", "female", "law", 3);
        fake.pending.onSaved();
        assertEquals(Integer.valueOf(2), edit.step().getValue());
        assertEquals("law", edit.saved().getValue().faculty);
        edit.submitPreferences("400", "600", Collections.singletonList("tidy"), false);
        fake.pending.onSaved();
        assertEquals(ProfileSetupViewModel.State.DONE, edit.state().getValue());
        assertFalse(fake.calls.contains("savePrivacy"));
    }
}
