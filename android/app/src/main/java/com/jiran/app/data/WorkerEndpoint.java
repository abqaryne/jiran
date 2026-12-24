package com.jiran.app.data;

import java.net.URI;

/** Builds a Worker address from the build setting. A login token may only go to an address that passes this check. */
final class WorkerEndpoint {
    private WorkerEndpoint() { }

    /**
     * @param baseUrl {@code BuildConfig.LISTING_API_BASE_URL}: one Worker serves every route (TASKS/E0/E0.2.md)
     * @param allowLocal true only in a build that uses the Firebase emulators
     * @return the address, or null when none is configured or it is not https (or this computer, for a local build)
     */
    static URI of(String baseUrl, String path, boolean allowLocal) {
        try {
            URI base = URI.create(baseUrl);
            boolean local = allowLocal && "http".equals(base.getScheme()) && "127.0.0.1".equals(base.getHost());
            boolean onlyHost = base.getHost() != null && base.getRawUserInfo() == null && base.getRawQuery() == null
                    && base.getRawFragment() == null && (base.getPath().isEmpty() || base.getPath().equals("/"));
            return onlyHost && (local || "https".equals(base.getScheme())) ? base.resolve(path) : null;
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }
}
