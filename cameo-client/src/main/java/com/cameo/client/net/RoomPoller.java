package com.cameo.client.net;

import com.cameo.common.protocol.ServerMessage;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Consulta periódicamente el buzón del jugador en segundo plano y entrega los resultados a través
 * de un {@code dispatcher} (en la UI: {@code Platform::runLater}), de modo que este paquete no
 * depende de JavaFX. Un poller sirve para una única estancia en una sala: tras {@link #stop()}
 * no vuelve a entregar nada.
 */
public class RoomPoller {
    public static final long DEFAULT_PERIOD_MILLIS = 1500;

    private final Callable<List<ServerMessage>> source;
    private final Consumer<List<ServerMessage>> onMessages;
    private final Consumer<ApiClientException> onError;
    private final Consumer<Runnable> dispatcher;
    private final long periodMillis;

    private ScheduledExecutorService executor;
    private volatile boolean stopped;
    private volatile boolean failing;
    private volatile Runnable onRecovered = () -> { };

    public RoomPoller(Callable<List<ServerMessage>> source, Consumer<List<ServerMessage>> onMessages,
                      Consumer<ApiClientException> onError, Consumer<Runnable> dispatcher) {
        this(source, onMessages, onError, dispatcher, DEFAULT_PERIOD_MILLIS);
    }

    public RoomPoller(Callable<List<ServerMessage>> source, Consumer<List<ServerMessage>> onMessages,
                      Consumer<ApiClientException> onError, Consumer<Runnable> dispatcher, long periodMillis) {
        if (periodMillis <= 0) {
            throw new IllegalArgumentException("El periodo debe ser positivo");
        }
        this.source = source;
        this.onMessages = onMessages;
        this.onError = onError;
        this.dispatcher = dispatcher;
        this.periodMillis = periodMillis;
    }

    /** Se invoca (vía dispatcher) cuando una consulta tiene éxito tras haber fallado la anterior. */
    public void setOnRecovered(Runnable onRecovered) {
        this.onRecovered = onRecovered == null ? () -> { } : onRecovered;
    }

    /** Idempotente. Con retardo fijo entre consultas: nunca hay dos solapadas. */
    public synchronized void start() {
        if (executor != null || stopped) {
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "cameo-room-poller");
            t.setDaemon(true);
            return t;
        });
        executor.scheduleWithFixedDelay(this::pollOnce, 0, periodMillis, TimeUnit.MILLISECONDS);
    }

    public synchronized void stop() {
        stopped = true;
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    public boolean isRunning() {
        return executor != null && !stopped;
    }

    /** Una consulta. Nunca lanza: una excepción cancelaría el resto de consultas programadas. */
    void pollOnce() {
        if (stopped) {
            return;
        }
        try {
            List<ServerMessage> messages = source.call();
            if (failing) {
                failing = false;
                dispatcher.accept(() -> {
                    if (!stopped) {
                        onRecovered.run();
                    }
                });
            }
            if (messages != null && !messages.isEmpty()) {
                dispatcher.accept(() -> {
                    if (!stopped) {
                        onMessages.accept(messages);
                    }
                });
            }
        } catch (ApiClientException e) {
            deliverError(e);
        } catch (Exception e) {
            deliverError(new ApiClientException(0, "Error inesperado al consultar mensajes"));
        }
    }

    private void deliverError(ApiClientException e) {
        failing = true;
        dispatcher.accept(() -> {
            if (!stopped) {
                onError.accept(e);
            }
        });
    }
}
