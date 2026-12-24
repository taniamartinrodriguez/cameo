package com.cameo.server.decorator;

import com.cameo.common.model.Movie;

/** Reemplaza años y cualquier número por "[####]". */
public class MaskNumbersHintDecorator extends HintTextDecorator {
    static final String MASK = "[####]";

    public MaskNumbersHintDecorator(HintText inner) {
        super(inner);
    }

    @Override
    protected String transform(String text, Movie movie) {
        return text.replaceAll("\\d+", java.util.regex.Matcher.quoteReplacement(MASK));
    }
}
