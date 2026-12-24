package com.jiran.app.ui.unit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.ProfileRepository;
import com.jiran.app.data.RoomCommuteGateway;
import com.jiran.app.data.UnitCommuteGateway;
import com.jiran.app.domain.profile.OwnProfile;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.Rule;
import org.junit.Test;

public final class UnitCommuteViewModelTest {
    @Rule public InstantTaskExecutorRule instant = new InstantTaskExecutorRule();
    private String faculty = "fsktm";
    private boolean profileFails;
    private int loads;
    private String asked;
    private RoomCommuteGateway.Callback pending;

    /** Only loadOwn is used here. */
    private final ProfileRepository profiles = (ProfileRepository) Proxy.newProxyInstance(
            ProfileRepository.class.getClassLoader(), new Class<?>[]{ProfileRepository.class}, (self, method, args) -> {
                assertEquals("loadOwn", method.getName());
                ProfileRepository.OwnCallback callback = (ProfileRepository.OwnCallback) args[0];
                if (profileFails) {
                    callback.onError(ProfileRepository.Problem.NETWORK);
                } else {
                    Map<String, Object> pub = new HashMap<>();
                    pub.put("faculty", faculty);
                    callback.onLoaded(OwnProfile.fromFields(pub, Collections.emptyMap(), Collections.emptyMap()));
                }
                return null;
            });

    private UnitCommuteViewModel model(boolean hasPlace) {
        return new UnitCommuteViewModel(profiles, (householdId, callback) -> {
            loads++;
            asked = householdId;
            pending = callback;
        }, "household", hasPlace);
    }

    @Test public void asksForThisHouseholdAfterTheFacultyIsKnown() {
        UnitCommuteViewModel model = model(true);
        assertEquals("household", asked);
        assertEquals("fsktm", model.faculty());
        assertEquals(UnitCommuteViewModel.State.LOADING, model.state());
        pending.success(null);
        assertEquals(UnitCommuteViewModel.State.READY, model.state());
    }

    @Test public void withoutFacultyOrAreaNothingIsAsked() {
        assertEquals(UnitCommuteViewModel.State.NO_AREA, model(false).state());
        faculty = null;
        assertEquals(UnitCommuteViewModel.State.NO_FACULTY, model(true).state());
        assertEquals(0, loads);
    }

    @Test public void retriesAfterAFailureAndIgnoresTheOldAnswer() {
        profileFails = true;
        UnitCommuteViewModel model = model(true);
        assertEquals(UnitCommuteViewModel.State.ERROR, model.state());
        profileFails = false;
        model.retry();
        RoomCommuteGateway.Callback first = pending;
        first.failure();
        model.retry();
        first.unavailable();
        assertEquals(UnitCommuteViewModel.State.LOADING, model.state());
        assertEquals(2, loads);
    }

    @Test public void theRealAppSaysThereIsNoEstimateYet() {
        UnitCommuteViewModel model = new UnitCommuteViewModel(profiles, new UnitCommuteGateway.Unavailable(), "h", true);
        assertEquals(UnitCommuteViewModel.State.UNAVAILABLE, model.state());
        assertNull(model.summary());
    }
}
