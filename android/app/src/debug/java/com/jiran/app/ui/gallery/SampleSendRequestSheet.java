package com.jiran.app.ui.gallery;

import android.graphics.Bitmap;
import com.jiran.app.data.SendRequestRepository;
import com.jiran.app.ui.request.SendRequestSheet;
import java.util.function.Consumer;

/** Send request with an in-memory request; no Firebase calls. */
public final class SampleSendRequestSheet extends SendRequestSheet {
    @Override protected void loadPhoto(String name, Consumer<Bitmap> done) {
        SamplePhotos.load(requireContext(), name, done);
    }

    @Override protected SendRequestRepository createRepository() { return SampleSendRequestRepository.INSTANCE; }
}
