package io.github.oleksandrkovalchuk.contextfutures;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ContextAwareExecutorTest {

    private static final ThreadLocal<String> CORRELATION_ID = new ThreadLocal<>();

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @AfterEach
    void tearDown() throws InterruptedException {
        CORRELATION_ID.remove();
        executor.shutdownNow();
        executor.awaitTermination(5, TimeUnit.SECONDS);
    }

    @Test
    void propagatesContextAndRestoresWorkerThreadState() throws Exception {
        executor.submit(() -> CORRELATION_ID.set("stale-worker")).get();

        ContextAwareExecutor contextAwareExecutor =
                ContextAwareExecutor.wrap(executor, new ThreadLocalPropagator<>(CORRELATION_ID));

        CORRELATION_ID.set("request-42");
        String propagated = CompletableFuture.supplyAsync(CORRELATION_ID::get, contextAwareExecutor).join();

        String workerAfter = executor.submit(CORRELATION_ID::get).get();

        assertEquals("request-42", propagated);
        assertEquals("stale-worker", workerAfter);
    }

    @Test
    void propagatesContextAcrossAsyncChain() {
        ContextAwareExecutor contextAwareExecutor =
                ContextAwareExecutor.wrap(executor, new ThreadLocalPropagator<>(CORRELATION_ID));

        CORRELATION_ID.set("request-77");
        String value = CompletableFuture.supplyAsync(CORRELATION_ID::get, contextAwareExecutor)
                .thenComposeAsync(
                        current -> CompletableFuture.completedFuture(current + ":" + CORRELATION_ID.get()),
                        contextAwareExecutor
                )
                .join();

        assertEquals("request-77:request-77", value);
    }

    private static final class ThreadLocalPropagator<T> implements ContextPropagator<T> {

        private final ThreadLocal<T> threadLocal;

        private ThreadLocalPropagator(ThreadLocal<T> threadLocal) {
            this.threadLocal = threadLocal;
        }

        @Override
        public T capture() {
            return threadLocal.get();
        }

        @Override
        public ContextScope install(T capturedContext) {
            T previous = threadLocal.get();
            if (capturedContext == null) {
                threadLocal.remove();
            } else {
                threadLocal.set(capturedContext);
            }
            return () -> {
                if (previous == null) {
                    threadLocal.remove();
                } else {
                    threadLocal.set(previous);
                }
            };
        }
    }
}
