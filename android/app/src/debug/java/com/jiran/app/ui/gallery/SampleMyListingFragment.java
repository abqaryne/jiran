package com.jiran.app.ui.gallery;

import android.graphics.Bitmap;
import com.jiran.app.data.MyListingRepository;
import com.jiran.app.data.OccupantOption;
import com.jiran.app.data.RoomAllocation;
import com.jiran.app.data.RoomRepository;
import com.jiran.app.domain.listing.ListingLifecycle;
import com.jiran.app.ui.listing.MyListingFragment;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/** Fictional prices reused from the E2.2 sample. No Firebase calls, even when accepting requests. */
public final class SampleMyListingFragment extends MyListingFragment {
    @Override protected void loadPhoto(String name, Consumer<Bitmap> done) {
        SamplePhotos.load(requireContext(), name, done);
    }

    @Override protected boolean allowsSampleData() { return true; }
    @Override protected void closeScreen() { requireActivity().finish(); }
    @Override protected MyListingRepository createRepository() { return sample(); }

    static MyListingRepository sample() {
        return new MyListingRepository() {
            private String status = "active";
            private long expiresAt = System.currentTimeMillis() - 1;
            private String requestStatus = "pending";
            private String occupant;
            private boolean smallOccupied;
            @Override public void load(String id, RoomRepository.Callback<Listing> callback) {
                callback.success(new Listing("sample-my-listing", "Residensi Melur", status, expiresAt, 150000, 300000,
                        SamplePhotos.name(0),
                        Arrays.asList(new RoomAllocation("sample-master", "master", 65000, true, null),
                                new RoomAllocation("sample-medium", "medium", 50000, false, null),
                                new RoomAllocation("sample-small", "small", 35000, smallOccupied, occupant)),
                        Collections.singletonList(new Request("sample-student", "Hi, I study at UM. "
                                + "Could I arrange a viewing of the medium Room?", requestStatus))));
            }
            @Override public void occupantOptions(String id, RoomRepository.Callback<List<OccupantOption>> callback) {
                long now = System.currentTimeMillis();
                callback.success(Arrays.asList(new OccupantOption("sample-ml", "ML", "FSKTM", 2, now - 12 * 60000L, true),
                        new OccupantOption("sample-nk", "NK", "Business", 3, now - 26 * 3600000L, false)));
            }
            @Override public void markOccupied(String id, String roomId, String occupantUid,
                    RoomRepository.Callback<Void> callback) {
                smallOccupied |= "sample-small".equals(roomId);
                occupant = smallOccupied ? occupantUid : null;
                callback.success(null);
            }
            @Override public void renew(String id, RoomRepository.Callback<Void> callback) {
                expiresAt = ListingLifecycle.renew(System.currentTimeMillis(), 2);
                status = "active";
                callback.success(null);
            }
            @Override public void closeIfFull(String id, RoomRepository.Callback<Void> callback) { callback.success(null); }
            @Override public void decide(String id, String requesterUid, String decision, RoomRepository.Callback<Void> callback) {
                requestStatus = ListingLifecycle.decide(requestStatus, decision);
                callback.success(null);
            }
        };
    }
}
