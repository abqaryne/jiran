package com.jiran.app.ui.rooms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.RoomsRepository;
import com.jiran.app.data.SearchRequestRepository;
import com.jiran.app.domain.rooms.RoomFilter;
import com.jiran.app.domain.rooms.SearchReading;
import com.jiran.app.domain.rooms.VacantRoomCard;
import com.jiran.app.ui.rooms.PlainSearchViewModel.State;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Rule;
import org.junit.Test;

public final class PlainSearchViewModelTest {
    @Rule public InstantTaskExecutorRule instant = new InstantTaskExecutorRule();

    private static final class Fake implements SearchRequestRepository {
        int calls;
        String text;
        String language;
        Callback callback;

        @Override public void read(String request, String requestLanguage, Callback next) {
            calls++;
            text = request;
            language = requestLanguage;
            callback = next;
        }
    }

    private static final RoomFilter UP_TO_550 = new RoomFilter.Builder().maxBudgetSen(55000L).build();
    private final Fake repository = new Fake();
    private final PlainSearchViewModel model = new PlainSearchViewModel(repository);

    private void ask(String text) {
        model.type(text);
        model.read();
    }

    @Test public void emptyOrTooLongTextIsNotSent() {
        for (String text : new String[]{"", "   ", null, String.join("", Collections.nCopies(301, "a"))}) {
            ask(text);
        }
        assertEquals(0, repository.calls);
        assertEquals(State.READY, model.state().getValue());
    }

    @Test public void sendsTheTrimmedTextOnceWithItsLanguage() {
        ask(" bilik bawah RM550 ");
        model.read();
        assertEquals(1, repository.calls);
        assertEquals("bilik bawah RM550", repository.text);
        assertEquals("ms", repository.language);
        assertEquals(State.READING, model.state().getValue());
    }

    @Test public void showsTheReadingAndTheUnmatchedWords() {
        ask("quiet room under RM550");
        repository.callback.understood(new SearchReading(UP_TO_550, Collections.singletonList("quiet")));
        assertEquals(State.UNDERSTOOD, model.state().getValue());
        assertEquals(UP_TO_550, model.draft());
        assertEquals(Collections.singletonList("quiet"), model.unmatched());
    }

    @Test public void anAnswerWithoutFiltersIsItsOwnState() {
        ask("somewhere nice");
        repository.callback.understood(new SearchReading(RoomFilter.empty(), Collections.singletonList("nice")));
        assertEquals(State.NOTHING, model.state().getValue());
    }

    @Test public void englishFallbackKeepsTheTextAndCanBeTriedAgain() {
        checkManualFallback("room under RM550", "en");
    }

    @Test public void malayFallbackKeepsTheTextAndCanBeTriedAgain() {
        checkManualFallback("bilik bawah RM550", "ms");
    }

    private void checkManualFallback(String text, String language) {
        ask(text);
        assertEquals(language, repository.language);
        repository.callback.failed(SearchRequestRepository.Problem.UNAVAILABLE);
        assertEquals(State.UNAVAILABLE, model.state().getValue());
        assertEquals(text, model.text());
        model.change(UP_TO_550);
        assertEquals(State.UNAVAILABLE, model.state().getValue());
        assertEquals(UP_TO_550, model.draft());

        model.read();
        assertEquals(2, repository.calls);
        assertTrue(model.draft().isEmpty());
        repository.callback.failed(SearchRequestRepository.Problem.SIGN_IN);
        assertEquals(State.SIGN_IN, model.state().getValue());
    }

    @Test public void pointsOutOneAmountReadAsMinimumAndMaximum() {
        ask("my budget is RM700");
        repository.callback.understood(new SearchReading(
                new RoomFilter.Builder().minBudgetSen(70000L).maxBudgetSen(70000L).build(), Collections.emptyList()));
        assertTrue(model.hasSingleAmountBudget());
        model.change(model.draft().toBuilder().minBudgetSen(null).build());
        assertFalse(model.hasSingleAmountBudget());
        assertEquals(Long.valueOf(70000), model.draft().maxBudgetSen);
    }

    /** FR6.1: the results stay as they are until the student confirms, and then use the manual filters' path. */
    @Test public void roomsChangeOnlyAfterTheDraftIsConfirmed() {
        RoomsViewModel rooms = new RoomsViewModel(new RoomsRepository() {
            @Override public void loadVacantRooms(Callback<Loaded> callback) {
                callback.success(new Loaded("FSKTM", Arrays.asList(room("cheap", 45000), room("dear", 90000))));
            }

            @Override public void saveRoom(String roomId, String listingId, Callback<Void> callback) { }

            @Override public void unsaveRoom(String roomId, Callback<Void> callback) { }
        });
        rooms.load();
        ask("room under RM550");
        repository.callback.understood(new SearchReading(UP_TO_550, Collections.emptyList()));
        assertEquals(2, rooms.getRooms().getValue().size());
        assertTrue(rooms.getFilter().getValue().isEmpty());

        rooms.applyFilter(model.draft());
        assertEquals(1, rooms.getRooms().getValue().size());
        assertEquals("cheap", rooms.getRooms().getValue().get(0).roomId);
    }

    private static VacantRoomCard room(String id, long priceSen) {
        return new VacantRoomCard(id, "listing-" + id, "small", priceSen, "Fictional Building", "kerinchi", "Kerinchi",
                null, true, 1L, false, "FSKTM", null, null);
    }
}
