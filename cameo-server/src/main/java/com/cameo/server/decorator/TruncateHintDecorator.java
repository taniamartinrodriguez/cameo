package com.cameo.server.decorator;

import com.cameo.common.model.Movie;

/** Limita el texto a los primeros N caracteres y añade "..." si fue recortado. */
public class TruncateHintDecorator extends HintTextDecorator {
    private final int maxChars;

    public TruncateHintDecorator(HintText inner, int maxChars) {
        super(inner);
        if (maxChars < 0) {
            throw new IllegalArgumentException("maxChars no puede ser negativo");
        }
        this.maxChars = maxChars;
    }

    @Override
    protected String transform(String text, Movie movie) {
        return text.length() <= maxChars ? text : text.substring(0, maxChars) + "...";
    }
}
