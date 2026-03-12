package io.github.oleksandrkovalchuk.contextfutures.micrometer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.oleksandrkovalchuk.contextfutures.ContextAwareExecutor;
import io.micrometer.context.ContextRegistry;
import io.micrometer.context.ContextSnapshotFactory;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class MicrometerPropagatorTest {

    private static final ThreadLocal<String> REQUEST_ID = new ThreadLocal<>();
    private static final String LOCAL_KEY = "local-request-id";
    private static final String GLOBAL_KEY = "global-request-id";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @AfterEach
    void tearDown() throws Exception {
        REQUEST_ID.remove();
        ContextRegistry.getInstance().removeThreadLocalAccessor(GLOBAL_KEY);
        executor.shutdownNow();
        executor.awaitTermination(5, TimeUnit.SECONDS);
    }

    @Test
    void propagatesRegisteredThreadLocalFromExplicitFactory() throws Exception {
        ContextRegistry registry = new ContextRegistry();
        registry.registerThreadLocalAccessor(LOCAL_KEY, REQUEST_ID::get, REQUEST_ID::set, REQUEST_ID::remove);

        ContextSnapshotFactory factory = ContextSnapshotFactory.builder()
                .contextRegistry(registry)
                .build();

        executor.submit(() -> REQUEST_ID.set("worker-stale")).get();
        ContextAwareExecutor contextAwareExecutor =
                ContextAwareExecutor.wrap(executor, MicrometerPropagator.of(factory));

        REQUEST_ID.set("request-101");
        String value = CompletableFuture.supplyAsync(REQUEST_ID::get, contextAwareExecutor)
                .thenComposeAsync(
                        current -> CompletableFuture.completedFuture(current + ":" + REQUEST_ID.get()),
                        contextAwareExecutor
                )
                .join();

        String workerAfter = executor.submit(REQUEST_ID::get).get();

        assertEquals("request-101:request-101", value);
        assertEquals("worker-stale", workerAfter);
    }

    @Test
    void globalFactoryUsesGlobalRegistry() throws Exception {
        ContextRegistry.getInstance()
                .registerThreadLocalAccessor(GLOBAL_KEY, REQUEST_ID::get, REQUEST_ID::set, REQUEST_ID::remove);

        executor.submit(() -> REQUEST_ID.set("worker-global")).get();
        ContextAwareExecutor contextAwareExecutor =
                ContextAwareExecutor.wrap(executor, MicrometerPropagator.global());

        REQUEST_ID.set("request-202");
        String value = CompletableFuture.supplyAsync(REQUEST_ID::get, contextAwareExecutor).join();
        String workerAfter = executor.submit(REQUEST_ID::get).get();

        assertEquals("request-202", value);
        assertEquals("worker-global", workerAfter);
    }
}
