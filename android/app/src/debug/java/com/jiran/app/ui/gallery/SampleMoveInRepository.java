package com.jiran.app.ui.gallery;

import com.jiran.app.data.MoveIn;
import com.jiran.app.data.MoveInRepository;
import com.jiran.app.data.RoomRepository;

/** Fictional move-in; no Firebase calls. Reopen a preview to reset it. */
final class SampleMoveInRepository implements MoveInRepository {
    static final SampleMoveInRepository INSTANCE = new SampleMoveInRepository();
    private boolean confirmed;

    void reset() { confirmed = false; }

    @Override public void pending(RoomRepository.Callback<MoveIn> callback) {
        callback.success(confirmed ? null : new MoveIn("sample-small", "small", 45000, "Fictional Sample Residence",
                "C-12-3", "Aisyah", 3, 3));
    }

    @Override public void confirm(String roomId, RoomRepository.Callback<Void> callback) {
        confirmed = true;
        callback.success(null);
    }
}
