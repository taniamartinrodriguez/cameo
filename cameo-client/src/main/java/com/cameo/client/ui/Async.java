package com.cameo.client.ui;

import com.cameo.client.net.ApiClientException;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javafx.application.Platform;

/** Ejecuta llamadas de red bloqueantes fuera del hilo de JavaFX y devuelve el resultado a este. */
final class Async {
    private static final ExecutorService POOL = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "cameo-http");
        t.setDaemon(true);
        return t;
    });

    private Async() { }

    static <T> void run(Callable<T> task, Consumer<T> onSuccess, Consumer<ApiClientException> onError) {
        POOL.submit(() -> {
            try {
                T result = task.call();
                Platform.runLater(() -> onSuccess.accept(result));
            } catch (ApiClientException e) {
                Platform.runLater(() -> onError.accept(e));
            } catch (Exception e) {
                Platform.runLater(() -> onError.accept(new ApiClientException(0, "Error inesperado")));
            }
        });
    }
}
