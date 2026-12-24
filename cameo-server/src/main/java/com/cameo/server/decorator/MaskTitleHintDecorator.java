package com.cameo.server.decorator;

import com.cameo.common.model.Movie;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reemplaza el título de la película (sin distinguir mayúsculas) por "[***]". */
public class MaskTitleHintDecorator extends HintTextDecorator {
    static final String MASK = "[***]";

    public MaskTitleHintDecorator(HintText inner) {
        super(inner);
    }

    @Override
    protected String transform(String text, Movie movie) {
        String title = movie.title();
        if (title == null || title.isBlank()) {
            return text;
        }
        Pattern p = Pattern.compile(Pattern.quote(title.strip()),
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        return p.matcher(text).replaceAll(Matcher.quoteReplacement(MASK));
    }
}
