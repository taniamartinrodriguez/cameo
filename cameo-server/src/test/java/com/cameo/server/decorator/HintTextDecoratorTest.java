package com.cameo.server.decorator;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.common.model.Movie;
import java.util.List;
import org.junit.jupiter.api.Test;

class HintTextDecoratorTest {
    private static Movie movie(String title, String overview) {
        return new Movie(1, title, List.of(), 7.0, 100, overview);
    }

    @Test
    void baseReturnsOverviewAsIs() {
        assertEquals("Hola", new BaseOverviewHint().render(movie("X", "Hola")));
    }

    @Test
    void baseHandlesNullOverview() {
        assertEquals("", new BaseOverviewHint().render(movie("X", null)));
    }

    @Test
    void maskTitleIsCaseInsensitive() {
        Movie m = movie("Matrix", "En MATRIX y en matrix y en Matrix.");
        assertEquals("En [***] y en [***] y en [***].",
                new MaskTitleHintDecorator(new BaseOverviewHint()).render(m));
    }

    @Test
    void maskTitleWithRegexCharactersDoesNotBreak() {
        Movie m = movie("Se7en?", "Se7en? es oscura. Se7en tambien.");
        assertEquals("[***] es oscura. Se7en tambien.",
                new MaskTitleHintDecorator(new BaseOverviewHint()).render(m));
    }

    @Test
    void maskTitleWithBlankTitleLeavesTextUntouched() {
        assertEquals("texto", new MaskTitleHintDecorator(new BaseOverviewHint())
                .render(movie("  ", "texto")));
    }

    @Test
    void maskNumbersHidesYears() {
        Movie m = movie("X", "Ocurre en 1999 y termina en 2024 con 3 muertos.");
        assertEquals("Ocurre en [####] y termina en [####] con [####] muertos.",
                new MaskNumbersHintDecorator(new BaseOverviewHint()).render(m));
    }

    @Test
    void truncateCutsAndAppendsEllipsis() {
        assertEquals("Hola mun...", new TruncateHintDecorator(new BaseOverviewHint(), 8)
                .render(movie("X", "Hola mundo cruel")));
    }

    @Test
    void truncateLeavesShortTextUntouched() {
        assertEquals("Hola", new TruncateHintDecorator(new BaseOverviewHint(), 10)
                .render(movie("X", "Hola")));
    }

    @Test
    void truncateRejectsNegativeLength() {
        assertThrows(IllegalArgumentException.class,
                () -> new TruncateHintDecorator(new BaseOverviewHint(), -1));
    }

    @Test
    void fullChainFromSpec() {
        Movie m = movie("Matrix", "En 1999 Matrix cambia todo. Neo descubre la verdad sobre matrix.");
        HintText hint = new TruncateHintDecorator(new MaskNumbersHintDecorator(
                new MaskTitleHintDecorator(new BaseOverviewHint())), 30);
        assertEquals("En [####] [***] cambia todo. N...", hint.render(m));
    }

    @Test
    void truncatingLastNeverLeaksPartialTitle() {
        Movie m = movie("Matrix", "Es la historia de Matrix.");
        String out = new TruncateHintDecorator(
                new MaskTitleHintDecorator(new BaseOverviewHint()), 20).render(m);
        assertFalse(out.toLowerCase().contains("matr"));
    }
}
