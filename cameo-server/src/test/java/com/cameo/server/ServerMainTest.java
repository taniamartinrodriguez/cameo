package com.cameo.server;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.server.tmdb.DemoMovieRepository;
import com.cameo.server.tmdb.TmdbCache;
import org.junit.jupiter.api.Test;

class ServerMainTest {
    @Test
    void defaults() {
        ServerMain.Config c = ServerMain.parseArgs(new String[0]);
        assertFalse(c.demo());
        assertEquals(8080, c.port());
        assertEquals("0.0.0.0", c.host());
    }

    @Test
    void parsesFlags() {
        ServerMain.Config c = ServerMain.parseArgs(new String[] {"--demo", "--port", "9090", "--host", "127.0.0.1"});
        assertTrue(c.demo());
        assertEquals(9090, c.port());
        assertEquals("127.0.0.1", c.host());
    }

    @Test
    void rejectsBadArguments() {
        assertThrows(IllegalArgumentException.class, () -> ServerMain.parseArgs(new String[] {"--port"}));
        assertThrows(IllegalArgumentException.class, () -> ServerMain.parseArgs(new String[] {"--port", "abc"}));
        assertThrows(IllegalArgumentException.class, () -> ServerMain.parseArgs(new String[] {"--port", "70000"}));
        assertThrows(IllegalArgumentException.class, () -> ServerMain.parseArgs(new String[] {"--host"}));
        assertThrows(IllegalArgumentException.class, () -> ServerMain.parseArgs(new String[] {"--wat"}));
    }

    @Test
    void missingApiKeyWithoutDemoFailsWithClearMessage() {
        ServerMain.Config c = ServerMain.parseArgs(new String[0]);
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> ServerMain.buildRepository(c, name -> null));
        assertTrue(e.getMessage().contains("TMDB_API_KEY"));
        assertTrue(e.getMessage().contains("--demo"));
    }

    @Test
    void demoModeNeedsNoKey() {
        ServerMain.Config c = ServerMain.parseArgs(new String[] {"--demo"});
        assertInstanceOf(DemoMovieRepository.class, ServerMain.buildRepository(c, name -> null));
    }

    @Test
    void realRepositoryIsWrappedInCache() {
        ServerMain.Config c = ServerMain.parseArgs(new String[0]);
        assertInstanceOf(TmdbCache.class, ServerMain.buildRepository(c, name -> "fake-key"));
    }
}
