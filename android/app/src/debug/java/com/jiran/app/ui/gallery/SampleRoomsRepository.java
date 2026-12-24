package com.jiran.app.ui.gallery;

import com.jiran.app.data.RoomsRepository;

/** The Rooms tab and Saved rooms of the sample app: the same fictional Units as Room details. */
final class SampleRoomsRepository implements RoomsRepository {
    @Override public void loadVacantRooms(Callback<Loaded> callback) {
        callback.success(new Loaded("FSKTM", SampleRoomDetailsRepository.INSTANCE.vacantRooms()));
    }

    @Override public void saveRoom(String roomId, String listingId, Callback<Void> callback) {
        SampleRoomDetailsRepository.INSTANCE.save(roomId, true);
        callback.success(null);
    }

    @Override public void unsaveRoom(String roomId, Callback<Void> callback) {
        SampleRoomDetailsRepository.INSTANCE.save(roomId, false);
        callback.success(null);
    }
}
