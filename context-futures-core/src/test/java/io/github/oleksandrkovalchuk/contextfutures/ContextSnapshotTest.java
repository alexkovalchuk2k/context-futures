package io.github.oleksandrkovalchuk.contextfutures;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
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

    @Test
    void installClosesScopesInReverseOrder() {
        List<String> events = new ArrayList<>();
        ContextSnapshot snapshot = ContextSnapshot.capture(
                new RecordingPropagator("first", events),
                new RecordingPropagator("second", events)
        );

        try (ContextScope ignored = snapshot.install()) {
            assertEquals(List.of("install:first", "install:second"), events);
        }

        assertEquals(
                List.of("install:first", "install:second", "close:second", "close:first"),
                events
        );
    }

    @Test
    void installClosesAlreadyInstalledScopesWhenLaterInstallFails() {
        List<String> events = new ArrayList<>();
        ContextSnapshot snapshot = ContextSnapshot.capture(
                new RecordingPropagator("first", events),
                new FailingPropagator(events)
        );

        IllegalStateException exception = assertThrows(IllegalStateException.class, snapshot::install);

        assertEquals("boom", exception.getMessage());
        assertEquals(List.of("install:first", "install:second", "close:first"), events);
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

    private record RecordingPropagator(String name, List<String> events) implements ContextPropagator<String> {

        @Override
        public String capture() {
            return name;
        }

        @Override
        public ContextScope install(String capturedContext) {
            events.add("install:" + capturedContext);
            return () -> events.add("close:" + capturedContext);
        }
    }

    private record FailingPropagator(List<String> events) implements ContextPropagator<String> {

        @Override
        public String capture() {
            return "second";
        }

        @Override
        public ContextScope install(String capturedContext) {
            events.add("install:" + capturedContext);
            throw new IllegalStateException("boom");
        }
    }
}
