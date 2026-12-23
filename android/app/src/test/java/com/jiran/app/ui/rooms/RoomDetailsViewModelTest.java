package com.jiran.app.ui.rooms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.jiran.app.data.RoomDetailsRepository;
import com.jiran.app.domain.rooms.ReportReason;
import com.jiran.app.domain.rooms.RoomDetails;
import org.junit.Rule;
import org.junit.Test;

public final class RoomDetailsViewModelTest {
    @Rule public InstantTaskExecutorRule instant = new InstantTaskExecutorRule();

    private static final class Fake implements RoomDetailsRepository {
        Callback<RoomDetails> load;
        Callback<Void> save;
        Callback<Void> report;
        Boolean savedTarget;
        String note;
        int loads;
        @Override public void load(String roomId, Callback<RoomDetails> callback) {
            loads++;
            load = callback;
        }
        @Override public void setSaved(String roomId, String listingId, boolean saved, Callback<Void> callback) {
            savedTarget = saved;
            save = callback;
        }
        @Override public void reportListing(String listingId, ReportReason reason, String value,
                Callback<Void> callback) {
            note = value;
            report = callback;
        }
    }

    private static RoomDetails details(boolean host) {
        RoomDetails.Builder b = new RoomDetails.Builder();
        b.roomId = "room";
        b.listingId = "listing";
        b.vacant = true;
        b.listingStatus = "active";
        b.viewerIsHost = host;
        return b.build();
    }

    private static RoomDetailsViewModel ready(Fake fake, boolean host) {
        RoomDetailsViewModel model = new RoomDetailsViewModel("room", fake);
        fake.load.success(details(host));
        return model;
    }

    @Test public void loadsThenShowsTheRoom() {
        Fake fake = new Fake();
        RoomDetailsViewModel model = new RoomDetailsViewModel("room", fake);
        assertEquals(RoomDetailsViewModel.State.LOADING, model.state());
        fake.load.success(details(false));
        assertEquals(RoomDetailsViewModel.State.READY, model.state());
        assertEquals("listing", model.details().listingId);
    }

    @Test public void problemsMapToGoneAuthAndError() {
        Fake fake = new Fake();
        RoomDetailsViewModel model = new RoomDetailsViewModel("room", fake);
        fake.load.failure(RoomDetailsRepository.Problem.GONE);
        assertEquals(RoomDetailsViewModel.State.GONE, model.state());
        model.load();
        fake.load.failure(RoomDetailsRepository.Problem.AUTH);
        assertEquals(RoomDetailsViewModel.State.AUTH, model.state());
        model.load();
        fake.load.failure(RoomDetailsRepository.Problem.NETWORK);
        assertEquals(RoomDetailsViewModel.State.ERROR, model.state());
        assertEquals(3, fake.loads);
    }

    @Test public void saveShowsAtOnceAndKeepsItOnSuccess() {
        Fake fake = new Fake();
        RoomDetailsViewModel model = ready(fake, false);
        model.toggleSave();
        assertTrue(model.details().saved);
        assertTrue(model.saving());
        assertEquals(Boolean.TRUE, fake.savedTarget);
        fake.save.success(null);
        assertTrue(model.details().saved);
        assertEquals(RoomDetailsViewModel.Notice.SAVED, model.takeNotice());
        assertEquals(RoomDetailsViewModel.Notice.NONE, model.takeNotice());
    }

    @Test public void failedSaveGoesBack() {
        Fake fake = new Fake();
        RoomDetailsViewModel model = ready(fake, false);
        model.toggleSave();
        fake.save.failure(RoomDetailsRepository.Problem.NETWORK);
        assertFalse(model.details().saved);
        assertFalse(model.saving());
        assertEquals(RoomDetailsViewModel.Notice.SAVE_FAILED, model.takeNotice());
    }

    @Test public void reportSendsOnceAndMarksReported() {
        Fake fake = new Fake();
        RoomDetailsViewModel model = ready(fake, false);
        assertTrue(model.report(ReportReason.NOT_REAL, " note "));
        assertTrue(model.reporting());
        assertFalse("no second send while one runs", model.report(ReportReason.NOT_REAL, ""));
        fake.report.success(null);
        assertTrue(model.reported());
        assertEquals(RoomDetailsViewModel.Notice.REPORT_SENT, model.takeNotice());
    }

    @Test public void repeatedReportCountsAsReported() {
        Fake fake = new Fake();
        RoomDetailsViewModel model = ready(fake, false);
        model.report(ReportReason.OTHER, "");
        fake.report.failure(RoomDetailsRepository.Problem.ALREADY);
        assertTrue(model.reported());
        assertEquals(RoomDetailsViewModel.Notice.REPORT_ALREADY, model.takeNotice());
    }

    @Test public void failedReportCanBeSentAgain() {
        Fake fake = new Fake();
        RoomDetailsViewModel model = ready(fake, false);
        model.report(ReportReason.OTHER, "");
        fake.report.failure(RoomDetailsRepository.Problem.NETWORK);
        assertFalse(model.reported());
        assertEquals(RoomDetailsViewModel.Notice.REPORT_FAILED, model.takeNotice());
        assertTrue(model.report(ReportReason.OTHER, ""));
    }

    @Test public void tooLongNoteAndHostReportAreRefused() {
        Fake fake = new Fake();
        RoomDetailsViewModel model = ready(fake, false);
        String tooLong = new String(new char[ReportReason.NOTE_MAX + 1]).replace('\0', 'x');
        assertFalse(model.report(ReportReason.OTHER, tooLong));
        assertEquals(null, fake.report);
        Fake hostFake = new Fake();
        RoomDetailsViewModel host = ready(hostFake, true);
        assertFalse(host.report(ReportReason.NOT_REAL, ""));
        assertEquals(null, hostFake.report);
    }
}
