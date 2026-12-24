package com.cameo.server.tmdb;

/** Error al hablar con TMDB. Nunca incluye la URL (contiene la API key). */
public class TmdbApiException extends RuntimeException {
    private final int statusCode;

    public TmdbApiException(String message) {
        this(message, -1, null);
    }

    public TmdbApiException(String message, Throwable cause) {
        this(message, -1, cause);
    }

    public TmdbApiException(String message, int statusCode) {
        this(message, statusCode, null);
    }

    private TmdbApiException(String message, int statusCode, Throwable cause) {
        super(message, cause);
        this.statusCode = statusCode;
    }

    /** Código HTTP, o -1 si el fallo no fue una respuesta HTTP. */
    public int getStatusCode() {
        return statusCode;
    }
}
