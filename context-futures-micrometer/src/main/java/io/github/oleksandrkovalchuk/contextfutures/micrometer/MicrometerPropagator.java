package io.github.oleksandrkovalchuk.contextfutures.micrometer;

import io.github.oleksandrkovalchuk.contextfutures.ContextPropagator;
import io.github.oleksandrkovalchuk.contextfutures.ContextScope;
import io.micrometer.context.ContextRegistry;
import io.micrometer.context.ContextSnapshotFactory;
import java.util.Objects;

/**
 * Bridges Micrometer context-propagation snapshots into the {@code context-futures}
 * {@link ContextPropagator} abstraction.
 */
public final class MicrometerPropagator implements ContextPropagator<io.micrometer.context.ContextSnapshot> {

    private final ContextSnapshotFactory contextSnapshotFactory;

    private MicrometerPropagator(ContextSnapshotFactory contextSnapshotFactory) {
        this.contextSnapshotFactory = contextSnapshotFactory;
    }

    public static MicrometerPropagator global() {
        return of(ContextSnapshotFactory.builder()
                .contextRegistry(ContextRegistry.getInstance())
                .build());
    }

    public static MicrometerPropagator of(ContextSnapshotFactory factory) {
        Objects.requireNonNull(factory, "factory must not be null");
        return new MicrometerPropagator(factory);
    }

    @Override
    public io.micrometer.context.ContextSnapshot capture() {
        return contextSnapshotFactory.captureAll();
    }

    @Override
    public ContextScope install(io.micrometer.context.ContextSnapshot capturedContext) {
        Objects.requireNonNull(capturedContext, "capturedContext must not be null");
        io.micrometer.context.ContextSnapshot.Scope scope = capturedContext.setThreadLocals();
        return scope::close;
    }
}
