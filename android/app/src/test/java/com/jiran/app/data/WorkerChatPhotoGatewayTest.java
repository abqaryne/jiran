package com.jiran.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.Map;
import org.junit.Test;

public final class WorkerChatPhotoGatewayTest {
    @Test
    public void acceptsOnlyACloudinaryAddress() {
        String url = "https://res.cloudinary.com/sample/image/upload/v1/chats/a.jpg";
        assertEquals(url, WorkerChatPhotoGateway.photoUrl(Map.of("photoUrl", url)));
        assertThrows(IllegalArgumentException.class,
                () -> WorkerChatPhotoGateway.photoUrl(Map.of("photoUrl", "https://example.test/a.jpg")));
        assertThrows(IllegalArgumentException.class, () -> WorkerChatPhotoGateway.photoUrl(Map.of()));
        assertThrows(IllegalArgumentException.class, () -> WorkerChatPhotoGateway.photoUrl(null));
    }
}
