package com.jiran.app.data;

import com.jiran.app.domain.rooms.ReportReason;
import com.jiran.app.domain.rooms.RoomDetails;

/** E4.1 Room details: loads one Room with its Listing, saves it and reports the Listing. Callbacks on the main thread. */
public interface RoomDetailsRepository {

    /** GONE: the Room or its Listing does not exist, or is a draft. ALREADY: this student already reported it. */
    enum Problem { AUTH, NETWORK, GONE, ALREADY, UNKNOWN }

    interface Callback<T> {
        void success(T value);

        void failure(Problem problem);
    }

    void load(String roomId, Callback<RoomDetails> callback);

    void setSaved(String roomId, String listingId, boolean saved, Callback<Void> callback);

    /** Writes {@code reports/{listingId}_{uid}} with targetType {@code listing}; one report per student per Listing. */
    void reportListing(String listingId, ReportReason reason, String note, Callback<Void> callback);
}
