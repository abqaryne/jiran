package com.jiran.app.data;

/** E5.3: the person's side of a move-in. The Host's side is {@link MyListingRepository#markOccupied}. */
public interface MoveInRepository {
    /** The Room that waits for my confirmation, or null when there is none. */
    void pending(RoomRepository.Callback<MoveIn> callback);
    /** Succeeds only after the server saved it. It cannot be undone or repeated. */
    void confirm(String roomId, RoomRepository.Callback<Void> callback);
}
