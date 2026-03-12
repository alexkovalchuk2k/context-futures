package io.github.oleksandrkovalchuk.contextfutures.slf4j;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.oleksandrkovalchuk.contextfutures.ContextAwareExecutor;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

class MdcPropagatorTest {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @AfterEach
    void tearDown() throws InterruptedException {
        MDC.clear();
        executor.shutdownNow();
        executor.awaitTermination(5, TimeUnit.SECONDS);
    }

    @Test
    void propagatesMdcAndRestoresWorkerContext() throws Exception {
        executor.submit(() -> MDC.put("requestId", "worker-stale")).get();

        ContextAwareExecutor contextAwareExecutor = ContextAwareExecutor.wrap(executor, new MdcPropagator());

        MDC.put("requestId", "request-99");
        String value = CompletableFuture.supplyAsync(() -> MDC.get("requestId"), contextAwareExecutor).join();
        String workerAfter = executor.submit(() -> MDC.get("requestId")).get();

        assertEquals("request-99", value);
        assertEquals("worker-stale", workerAfter);
    }

    @Test
    void clearsCapturedNullValues() throws Exception {
        executor.submit(() -> MDC.put("requestId", "worker-stale")).get();

        ContextAwareExecutor contextAwareExecutor = ContextAwareExecutor.wrap(executor, new MdcPropagator());

        MDC.clear();
        String value = CompletableFuture.supplyAsync(() -> MDC.get("requestId"), contextAwareExecutor).join();
        String workerAfter = executor.submit(() -> MDC.get("requestId")).get();

        assertNull(value);
        assertEquals("worker-stale", workerAfter);
    }
}
