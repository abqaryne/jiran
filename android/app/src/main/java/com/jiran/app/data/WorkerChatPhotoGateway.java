package com.jiran.app.data;

import java.util.Map;

/** E5.2: live {@link ChatPhotoGateway} on {@code POST /chats/{chatId}/photos} of the Worker. */
public final class WorkerChatPhotoGateway implements ChatPhotoGateway {
    @Override
    public void upload(String chatId, byte[] jpeg, Callback callback) {
        WorkerApi.postJpeg("/chats/" + chatId + "/photos", jpeg, WorkerChatPhotoGateway::photoUrl,
                new WorkerApi.Callback<String>() {
                    @Override
                    public void success(String url) {
                        callback.uploaded(url);
                    }

                    @Override
                    public void failure(WorkerApi.Problem problem) {
                        if (problem == WorkerApi.Problem.NOT_CONFIGURED) {
                            callback.unavailable();
                        } else {
                            callback.failed();
                        }
                    }
                });
    }

    /** The Rules refuse a message with any other host. */
    static String photoUrl(Object payload) {
        Object url = payload instanceof Map ? ((Map<?, ?>) payload).get("photoUrl") : null;
        if (!(url instanceof String) || !((String) url).startsWith("https://res.cloudinary.com/")) {
            throw new IllegalArgumentException("Invalid photo response");
        }
        return (String) url;
    }
}
