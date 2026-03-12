package io.github.oleksandrkovalchuk.contextfutures;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class ContextSnapshotTest {

    private static final ThreadLocal<String> REQUEST_ID = new ThreadLocal<>();

    @Test
    void wrapSupplierRestoresPreviousValue() {
        REQUEST_ID.set("request-1");
        ContextSnapshot snapshot = ContextSnapshot.capture(new ThreadLocalPropagator<>(REQUEST_ID));
        REQUEST_ID.set("outer");

        String value = snapshot.wrapSupplier(REQUEST_ID::get).get();

        assertEquals("request-1", value);
        assertEquals("outer", REQUEST_ID.get());
    }

    @Test
    void wrapRunnableRestoresThreadLocalAfterMutation() {
        REQUEST_ID.set("request-2");
        ContextSnapshot snapshot = ContextSnapshot.capture(new ThreadLocalPropagator<>(REQUEST_ID));
        REQUEST_ID.remove();
        AtomicReference<String> inside = new AtomicReference<>();

        snapshot.wrap(() -> {
            inside.set(REQUEST_ID.get());
            REQUEST_ID.set("changed-inside");
        }).run();

        assertEquals("request-2", inside.get());
        assertNull(REQUEST_ID.get());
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
