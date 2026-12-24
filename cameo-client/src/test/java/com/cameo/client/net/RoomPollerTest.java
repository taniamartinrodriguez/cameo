package com.cameo.client.net;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.common.protocol.ServerMessage;
import com.cameo.common.protocol.ServerMessageType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class RoomPollerTest {
    private final ServerMessage joined =
            new ServerMessage(ServerMessageType.PLAYER_JOINED, Map.of("nickname", "Ana"));

    private final List<Runnable> queue = new ArrayList<>();           // dispatcher manual
    private final List<List<ServerMessage>> delivered = new ArrayList<>();
    private final List<ApiClientException> errors = new ArrayList<>();

    private RoomPoller manual(java.util.concurrent.Callable<List<ServerMessage>> source) {
        return new RoomPoller(source, delivered::add, errors::add, queue::add, 1000);
    }

    private void flush() {
        List<Runnable> copy = new ArrayList<>(queue);
        queue.clear();
        copy.forEach(Runnable::run);
    }

    @Test
    void messagesAreDeliveredThroughTheDispatcherNotDirectly() {
        RoomPoller p = manual(() -> List.of(joined));
        p.pollOnce();
        assertTrue(delivered.isEmpty());   // aún no: espera al "hilo de UI"
        flush();
        assertEquals(List.of(List.of(joined)), delivered);
    }

    @Test
    void emptyResultsAreNotDelivered() {
        manual(List::of).pollOnce();
        assertTrue(queue.isEmpty());
    }

    @Test
    void apiErrorsGoToOnError() {
        manual(() -> { throw new ApiClientException(404, "La sala no existe"); }).pollOnce();
        flush();
        assertEquals(1, errors.size());
        assertEquals(404, errors.get(0).getStatusCode());
        assertTrue(delivered.isEmpty());
    }

    @Test
    void unexpectedExceptionsBecomeApiClientExceptionAndDoNotEscape() {
        manual(() -> { throw new IllegalStateException("boom"); }).pollOnce();
        flush();
        assertEquals(1, errors.size());
        assertEquals(0, errors.get(0).getStatusCode());
        assertFalse(errors.get(0).getMessage().contains("boom"));
    }

    @Test
    void afterStopNothingIsPolledOrDelivered() {
        AtomicInteger calls = new AtomicInteger();
        RoomPoller p = manual(() -> { calls.incrementAndGet(); return List.of(joined); });
        p.pollOnce();           // encola una entrega
        p.stop();
        flush();                // la entrega encolada se ignora
        assertTrue(delivered.isEmpty());
        p.pollOnce();           // y ya no se consulta
        assertEquals(1, calls.get());
        assertTrue(queue.isEmpty());
        assertFalse(p.isRunning());
    }

    @Test
    void recoveryIsSignalledOnceAfterFailuresAndNotOnFirstSuccess() {
        boolean[] fail = {false};
        int[] recovered = {0};
        RoomPoller p = manual(() -> {
            if (fail[0]) throw new ApiClientException(0, "sin conexión");
            return List.of();
        });
        p.setOnRecovered(() -> recovered[0]++);

        p.pollOnce(); flush();
        assertEquals(0, recovered[0]);           // nunca falló: nada que recuperar
        fail[0] = true;
        p.pollOnce(); p.pollOnce(); flush();
        assertEquals(2, errors.size());
        fail[0] = false;
        p.pollOnce(); p.pollOnce(); flush();
        assertEquals(1, recovered[0]);           // una sola vez
    }

    @Test
    void invalidPeriodIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new RoomPoller(List::of, m -> { }, e -> { }, Runnable::run, 0));
    }

    @Test
    void pollsRepeatedlyWithoutOverlapAndStartIsIdempotent() throws Exception {
        AtomicInteger calls = new AtomicInteger(), inFlight = new AtomicInteger(), maxInFlight = new AtomicInteger();
        CountDownLatch three = new CountDownLatch(3);
        RoomPoller p = new RoomPoller(() -> {
            maxInFlight.accumulateAndGet(inFlight.incrementAndGet(), Math::max);
            try {
                Thread.sleep(30); // más lento que el periodo (10 ms)
            } finally {
                inFlight.decrementAndGet();
            }
            calls.incrementAndGet();
            three.countDown();
            return List.of();
        }, m -> { }, e -> { }, Runnable::run, 10);

        p.start();
        p.start();
        assertTrue(p.isRunning());
        assertTrue(three.await(5, TimeUnit.SECONDS));
        p.stop();
        Thread.sleep(100);
        int after = calls.get();
        Thread.sleep(100);
        assertEquals(after, calls.get());     // parado de verdad
        assertEquals(1, maxInFlight.get());   // nunca solapadas
    }

    @Test
    void pollerThreadIsDaemonAndKeepsRunningAfterErrors() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        CountDownLatch enough = new CountDownLatch(3);
        RoomPoller p = new RoomPoller(() -> {
            assertTrue(Thread.currentThread().isDaemon());
            calls.incrementAndGet();
            enough.countDown();
            throw new ApiClientException(0, "sin conexión");
        }, m -> { }, e -> { }, Runnable::run, 10);
        p.start();
        assertTrue(enough.await(5, TimeUnit.SECONDS)); // un error no cancela las siguientes consultas
        p.stop();
    }
}
