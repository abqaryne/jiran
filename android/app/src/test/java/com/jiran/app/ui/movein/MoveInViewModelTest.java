package com.jiran.app.ui.movein;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.MoveIn;
import com.jiran.app.data.MoveInRepository;
import com.jiran.app.data.RoomRepository;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public final class MoveInViewModelTest {
    @Rule public InstantTaskExecutorRule instant = new InstantTaskExecutorRule();
    private final Fake repository = new Fake();
    private MoveInViewModel model;
    private final MoveIn room = new MoveIn("room", "small", 45000, "Sample", "C-12-3", "Aisyah", 2, 3);

    @Before public void open() { model = new MoveInViewModel(repository); }

    @Test public void confirmedShowsOnlyAfterTheServerSavedIt() {
        assertEquals(MoveInViewModel.State.LOADING, model.state());
        model.confirm();
        assertEquals(0, repository.confirms);
        repository.load.success(room);
        model.confirm();
        model.confirm();
        assertEquals(1, repository.confirms);
        assertEquals(MoveInViewModel.State.SAVING, model.state());
        repository.write.success(null);
        assertEquals(MoveInViewModel.State.CONFIRMED, model.state());
        model.reload();
        assertEquals(MoveInViewModel.State.CONFIRMED, model.state());
    }

    @Test public void nothingWaitingIsEmptyAndCannotBeConfirmed() {
        repository.load.success(null);
        assertEquals(MoveInViewModel.State.EMPTY, model.state());
        assertFalse(model.canConfirm());
    }

    @Test public void aFailedSaveCanBeTriedAgain() {
        repository.load.success(room);
        model.confirm();
        repository.write.failure(RoomRepository.Problem.NETWORK);
        assertEquals(MoveInViewModel.State.SAVE_ERROR, model.state());
        assertTrue(model.canConfirm());
        model.confirm();
        assertEquals(2, repository.confirms);
    }

    @Test public void loadErrorsRetryAndASignedOutSessionLeaves() {
        repository.load.failure(RoomRepository.Problem.NETWORK);
        assertEquals(MoveInViewModel.State.LOAD_ERROR, model.state());
        RoomRepository.Callback<MoveIn> stale = repository.load;
        model.reload();
        stale.success(null);
        assertEquals(MoveInViewModel.State.LOADING, model.state());
        repository.load.failure(RoomRepository.Problem.AUTH);
        assertEquals(MoveInViewModel.State.AUTH, model.state());
    }

    private static final class Fake implements MoveInRepository {
        private RoomRepository.Callback<MoveIn> load;
        private RoomRepository.Callback<Void> write;
        private int confirms;
        @Override public void pending(RoomRepository.Callback<MoveIn> callback) { load = callback; }
        @Override public void confirm(String roomId, RoomRepository.Callback<Void> callback) {
            confirms++;
            write = callback;
        }
    }
}
