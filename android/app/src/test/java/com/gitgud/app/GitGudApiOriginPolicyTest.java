package com.gitgud.app;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import java.net.URI;
import org.junit.Test;

public final class GitGudApiOriginPolicyTest {
    @Test public void allowsHttpsOriginsForDebugAndRelease() {
        assertTrue(GitGudApiOriginPolicy.isAllowed(URI.create("https://api.example.test"), false));
        assertTrue(GitGudApiOriginPolicy.isAllowed(URI.create("https://api.example.test"), true));
    }

    @Test public void allowsOnlyLoopbackHttpForDebugBuilds() {
        assertTrue(GitGudApiOriginPolicy.isAllowed(URI.create("http://127.0.0.1:3000"), true));
        assertTrue(GitGudApiOriginPolicy.isAllowed(URI.create("http://LOCALHOST:3000"), true));
        assertFalse(GitGudApiOriginPolicy.isAllowed(URI.create("http://127.0.0.1:3000"), false));
        assertFalse(GitGudApiOriginPolicy.isAllowed(URI.create("http://192.168.1.10:3000"), true));
        assertFalse(GitGudApiOriginPolicy.isAllowed(URI.create("http://example.test"), true));
    }

    @Test public void rejectsAmbiguousOrCredentialBearingOrigins() {
        assertFalse(GitGudApiOriginPolicy.isAllowed(URI.create("https://user:pass@example.test"), true));
        assertFalse(GitGudApiOriginPolicy.isAllowed(URI.create("https://example.test?redirect=elsewhere"), true));
        assertFalse(GitGudApiOriginPolicy.isAllowed(URI.create("file:///tmp/api"), true));
    }
    @Test public void canonicalPathsRetainEncodedQueryValues() {
        assertEquals(URI.create("https://api.example.test/api/assistant/receipt?requestId=a%2Fb"),
            GitGudApiOriginPolicy.resolveTarget("https://api.example.test", "/api/assistant/receipt?requestId=a%2Fb", false));
        assertEquals(URI.create("http://localhost:3000/api/fam/abc-123"),
            GitGudApiOriginPolicy.resolveTarget("http://localhost:3000", "/api/fam/abc-123", true));
    }

    @Test public void routeAliasesCannotBypassSessionOrLaneClassification() {
        for (String path : new String[]{"/api/foo/../auth/mobile-logout", "/api/auth/./mobile-logout",
                "/api/%61uth/mobile-logout", "/api/foo/%2e%2e/auth/mobile-logout", "/api/auth%2Fmobile-logout",
                "/api//auth/mobile-logout", "/api/auth/mobile-logout#fragment", "/api/", "//elsewhere.test/api/auth/mobile-logout",
                "https://elsewhere.test/api/auth/mobile-logout", "/api/\\auth/mobile-logout"}) {
            assertNull(path, GitGudApiOriginPolicy.resolveTarget("https://api.example.test", path, false));
        }
        assertNull(GitGudApiOriginPolicy.resolveTarget("http://example.test", "/api/sync/pull", false));
        assertNull(GitGudApiOriginPolicy.resolveTarget("https://user:pass@example.test", "/api/sync/pull", false));
    }
}
