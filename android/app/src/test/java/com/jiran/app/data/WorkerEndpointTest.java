package com.jiran.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public final class WorkerEndpointTest {
    private static String of(String base, boolean allowLocal) {
        java.net.URI address = WorkerEndpoint.of(base, "/search-request", allowLocal);
        return address == null ? null : address.toString();
    }

    @Test public void httpsHostIsAccepted() {
        assertEquals("https://worker.example/search-request", of("https://worker.example", false));
        assertEquals("https://worker.example/search-request", of("https://worker.example/", false));
    }

    @Test public void thisComputerIsAcceptedOnlyInAnEmulatorBuild() {
        assertEquals("http://127.0.0.1:8787/search-request", of("http://127.0.0.1:8787", true));
        assertNull(of("http://127.0.0.1:8787", false));
    }

    @Test public void anythingElseGetsNoToken() {
        for (String base : new String[]{"", "worker.example", "http://worker.example", "ftp://worker.example",
            "https://user:pass@worker.example", "https://worker.example/path", "https://worker.example?x=1",
            "https://worker.example#x", "https://", "not a url"}) {
            assertNull(base, of(base, true));
        }
    }
}
