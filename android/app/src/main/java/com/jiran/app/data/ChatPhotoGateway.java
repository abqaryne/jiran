package com.jiran.app.data;

/**
 * Uploads a chat photo (already resized on the phone to at most 1600 px, EXIF removed) to Cloudinary through the
 * Worker, like Listing photos (E2.1), and returns its https URL. The chat photo route is Aaron's part and does not
 * exist yet, so the app uses {@link Unavailable} until it lands.
 */
public interface ChatPhotoGateway {
    interface Callback {
        void uploaded(String url);
        void unavailable();
        void failed();
    }

    void upload(String chatId, byte[] jpeg, Callback callback);

    final class Unavailable implements ChatPhotoGateway {
        @Override public void upload(String chatId, byte[] jpeg, Callback callback) { callback.unavailable(); }
    }
}
