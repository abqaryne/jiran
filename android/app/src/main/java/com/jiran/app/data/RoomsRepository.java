package com.jiran.app.data;

import com.jiran.app.domain.rooms.VacantRoomCard;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * E3.1: Loads vacant rooms joined to active, unexpired listings and persists saved rooms
 * for the signed-in UM student. All callbacks arrive on the main thread.
 */
public interface RoomsRepository {

    enum Problem { AUTH, NETWORK, UNKNOWN }

    interface Callback<T> {
        void success(T value);

        void failure(Problem problem);
    }

    final class Loaded {
        public final String studentFaculty;
        public final List<VacantRoomCard> rooms;

        public Loaded(String studentFaculty, List<VacantRoomCard> rooms) {
            this.studentFaculty = studentFaculty;
            this.rooms = Collections.unmodifiableList(new ArrayList<>(rooms));
        }
    }

    void loadVacantRooms(Callback<Loaded> callback);

    void saveRoom(String roomId, String listingId, Callback<Void> callback);

    void unsaveRoom(String roomId, Callback<Void> callback);
}
