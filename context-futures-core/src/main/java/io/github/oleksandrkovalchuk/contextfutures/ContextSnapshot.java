package io.github.oleksandrkovalchuk.contextfutures;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.function.Supplier;

public final class ContextSnapshot {

    private static final ContextSnapshot EMPTY = new ContextSnapshot(List.of());

    private final List<Entry<?>> entries;

    private ContextSnapshot(List<Entry<?>> entries) {
        this.entries = List.copyOf(entries);
    }

    public static ContextSnapshot empty() {
        return EMPTY;
    }

    public static ContextSnapshot capture(ContextPropagator<?>... propagators) {
        return capture(Arrays.asList(propagators));
    }

    public static ContextSnapshot capture(Iterable<? extends ContextPropagator<?>> propagators) {
        Objects.requireNonNull(propagators, "propagators must not be null");
        List<Entry<?>> entries = new ArrayList<>();
        for (ContextPropagator<?> propagator : propagators) {
            Objects.requireNonNull(propagator, "propagators must not contain null");
            entries.add(Entry.capture(propagator));
        }
        if (entries.isEmpty()) {
            return EMPTY;
        }
        return new ContextSnapshot(entries);
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public List<ContextPropagator<?>> propagators() {
        List<ContextPropagator<?>> propagators = new ArrayList<>(entries.size());
        for (Entry<?> entry : entries) {
            propagators.add(entry.propagator());
        }
        return Collections.unmodifiableList(propagators);
    }

    public ContextScope install() {
        if (entries.isEmpty()) {
            return ContextScope.NO_OP;
        }
        List<ContextScope> scopes = new ArrayList<>(entries.size());
        try {
            for (Entry<?> entry : entries) {
                scopes.add(entry.install());
            }
            return () -> closeScopes(scopes);
        } catch (RuntimeException e) {
            closeScopes(scopes);
            throw e;
        }
    }

    public Runnable wrap(Runnable runnable) {
        Objects.requireNonNull(runnable, "runnable must not be null");
        if (entries.isEmpty()) {
            return runnable;
        }
        return () -> {
            try (ContextScope ignored = install()) {
                runnable.run();
            }
        };
    }

    public <T> Supplier<T> wrapSupplier(Supplier<T> supplier) {
        Objects.requireNonNull(supplier, "supplier must not be null");
        if (entries.isEmpty()) {
            return supplier;
        }
        return () -> {
            try (ContextScope ignored = install()) {
                return supplier.get();
            }
        };
    }

    public <T> Callable<T> wrapCallable(Callable<T> callable) {
        Objects.requireNonNull(callable, "callable must not be null");
        if (entries.isEmpty()) {
            return callable;
        }
        return () -> {
            try (ContextScope ignored = install()) {
                return callable.call();
            }
        };
    }

    private static void closeScopes(List<ContextScope> scopes) {
        RuntimeException failure = null;
        for (int index = scopes.size() - 1; index >= 0; index--) {
            try {
                scopes.get(index).close();
            } catch (RuntimeException e) {
                if (failure == null) {
                    failure = e;
                } else {
                    failure.addSuppressed(e);
                }
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    private record Entry<T>(ContextPropagator<T> propagator, T value) {

        private static <T> Entry<T> capture(ContextPropagator<T> propagator) {
            return new Entry<>(propagator, propagator.capture());
        }

        private ContextScope install() {
            return propagator.install(value);
        }
    }
}
