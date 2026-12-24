package com.jiran.app.ui.gallery;

import android.graphics.Bitmap;
import com.jiran.app.data.RoomCommuteGateway;
import com.jiran.app.data.RoomDetailsRepository;
import com.jiran.app.domain.rooms.RoomDetails;
import com.jiran.app.ui.rooms.RoomDetailsFragment;
import java.util.function.Consumer;

/** Room details with fictional data; no Firebase calls and no photo downloads. */
public final class SampleRoomDetailsFragment extends RoomDetailsFragment {
    @Override protected RoomDetailsRepository createRepository() { return SampleRoomDetailsRepository.INSTANCE; }

    @Override protected RoomCommuteGateway createCommuteGateway() { return new SampleRoomCommuteGateway(); }

    @Override protected void closeScreen() {
        if (getParentFragmentManager().getBackStackEntryCount() > 0) {
            getParentFragmentManager().popBackStack();
        } else {
            requireActivity().finish();
        }
    }

    @Override protected void openRoom(String roomId) {
        SampleRoomDetailsFragment next = new SampleRoomDetailsFragment();
        next.setArguments(args(roomId));
        getParentFragmentManager().beginTransaction().replace(android.R.id.content, next)
                .addToBackStack(roomId).commit();
    }

    @Override protected void openRequest(RoomDetails details) {
        SampleSendRequestRepository.INSTANCE.status = null;
        SampleSendRequestSheet sheet = new SampleSendRequestSheet();
        sheet.setArguments(requestArgs(details));
        sheet.show(getChildFragmentManager(), "send-request");
    }

    @Override protected void loadPhoto(String url, Consumer<Bitmap> done) { done.accept(null); }
}
