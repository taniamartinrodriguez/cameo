package com.cameo.client.net;

/**
 * Error al hablar con el servidor CAMEO. El mensaje es apto para mostrarlo al usuario y nunca
 * incluye la URL ni el identificador del jugador.
 */
public class ApiClientException extends RuntimeException {
    private final int statusCode;

    public ApiClientException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    /** Código HTTP, o 0 si el servidor no fue alcanzable / la petición no pudo completarse. */
    public int getStatusCode() {
        return statusCode;
    }
}
