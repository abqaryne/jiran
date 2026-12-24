package com.jiran.app.ui.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.Household;
import com.jiran.app.data.MatchProfileRepository;
import com.jiran.app.data.NotificationsRepository;
import com.jiran.app.data.ProfileRepository;
import com.jiran.app.data.RoomsRepository;
import com.jiran.app.domain.match.MatchAnswers;
import com.jiran.app.domain.rooms.VacantRoomCard;
import com.jiran.app.ui.unit.UnitDataSource;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public class HomeViewModelTest {
    @Rule public final InstantTaskExecutorRule instant = new InstantTaskExecutorRule();
    /** The last argument of the last call of each repository method: its callback. */
    private final Map<String, Object> calls = new HashMap<>();
    private HomeViewModel model;

    @SuppressWarnings("unchecked")
    private <T> T fake(Class<T> type) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> {
            if (args != null) { calls.put(method.getName(), args[args.length - 1]); }
            return null;
        });
    }

    @SuppressWarnings("unchecked")
    private <T> T call(String method) { return (T) calls.get(method); }

    @Before public void create() {
        model = new HomeViewModel(fake(ProfileRepository.class), fake(MatchProfileRepository.class),
                fake(RoomsRepository.class), fake(UnitDataSource.class), fake(NotificationsRepository.class));
        model.load();
    }

    private static VacantRoomCard card(int id) {
        return new VacantRoomCard("room" + id, "listing", "small", 45000, "Building", "area", "Area", null, true, id,
                false, "fsktm", null, null);
    }

    private void rooms(int count) {
        List<VacantRoomCard> cards = new ArrayList<>();
        for (int i = 0; i < count; i++) { cards.add(card(i)); }
        this.<RoomsRepository.Callback<RoomsRepository.Loaded>>call("loadVacantRooms")
                .success(new RoomsRepository.Loaded("fsktm", cards));
    }

    @Test public void showsNothingItDoesNotKnowYet() {
        assertEquals(HomeViewModel.Home.UNKNOWN, model.home());
        assertFalse(model.needsQuestions());
        assertEquals(HomeViewModel.Rooms.LOADING, model.roomsState());
    }

    @Test public void asksForTheQuestionsUntilAllAreAnswered() {
        MatchProfileRepository.Callback<MatchProfileRepository.Loaded> answers = call("load");
        answers.success(new MatchProfileRepository.Loaded(new MatchAnswers(), false, null, null));
        assertTrue(model.needsQuestions());
        MatchAnswers draft = new MatchAnswers();
        draft.smoking = false;
        answers.success(new MatchProfileRepository.Loaded(draft, true, null, null));
        assertEquals(1, model.answered());
        assertTrue(model.needsQuestions());
    }

    @Test public void showsOnlyTheNewestRooms() {
        rooms(HomeViewModel.MAX_ROOMS + 3);
        assertEquals(HomeViewModel.MAX_ROOMS, model.rooms().size());
        assertEquals("room8", model.rooms().get(0).roomId);
    }

    @Test public void aBookmarkThatIsNotSavedGoesBack() {
        rooms(1);
        model.toggleSave(model.rooms().get(0));
        assertTrue(model.rooms().get(0).saved);
        this.<RoomsRepository.Callback<Void>>call("saveRoom").failure(RoomsRepository.Problem.NETWORK);
        assertFalse(model.rooms().get(0).saved);
    }

    @Test public void aStudentWithAHouseholdSeesTheUnit() {
        this.<UnitDataSource.Callback<String>>call("loadMembership").onSuccess("household");
        assertEquals(HomeViewModel.Home.UNIT, model.home());
        Household household = new Household();
        household.name = " Unit A ";
        this.<UnitDataSource.Callback<Household>>call("loadHousehold").onSuccess(household);
        assertEquals("Unit A", model.unitName());
    }

    @Test public void oneFailedPartDoesNotBlockTheOthers() {
        this.<ProfileRepository.OwnCallback>call("loadOwn").onError(ProfileRepository.Problem.NETWORK);
        this.<UnitDataSource.Callback<String>>call("loadMembership").onSuccess(null);
        rooms(1);
        assertEquals(HomeViewModel.Home.NONE, model.home());
        assertEquals(HomeViewModel.Rooms.READY, model.roomsState());
        assertFalse(model.signedOut());
        this.<ProfileRepository.OwnCallback>call("loadOwn").onError(ProfileRepository.Problem.SIGN_IN_REQUIRED);
        assertTrue(model.signedOut());
    }
}
