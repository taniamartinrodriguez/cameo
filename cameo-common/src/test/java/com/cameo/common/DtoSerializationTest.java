package com.cameo.common;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.common.dto.*;
import com.cameo.common.model.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

class DtoSerializationTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void movieRoundTripKeepsReleaseYear() throws Exception {
        Movie m = new Movie(1, "Matrix", List.of("Acción"), 8.2, 136, "x", 1999);
        assertEquals(m, mapper.readValue(mapper.writeValueAsString(m), Movie.class));
    }

    @Test
    void sixArgConstructorDefaultsYearToZero() {
        assertEquals(0, new Movie(1, "A", List.of(), 1, 1, "").releaseYear());
    }

    @Test
    void voteRequestParsesEnum() throws Exception {
        VoteRequest r = mapper.readValue(
                "{\"playerId\":\"p\",\"movieId\":5,\"voteType\":\"YES\"}", VoteRequest.class);
        assertEquals(VoteType.YES, r.voteType());
        assertEquals(5L, r.movieId());
    }

    @Test
    void nullFieldsAreOmittedInResponses() throws Exception {
        String json = mapper.writeValueAsString(new VoteResponse(false, null));
        assertFalse(json.contains("movieId"));
        String start = mapper.writeValueAsString(new StartRoundResponse(
                GameModeType.CINEPHILE, null, null, null, null, "pista", 1, 3));
        assertFalse(start.contains("title"));
        assertTrue(start.contains("\"hint\":\"pista\""));
    }
}
