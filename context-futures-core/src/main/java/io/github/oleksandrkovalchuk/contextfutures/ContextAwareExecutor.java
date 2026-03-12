package io.github.oleksandrkovalchuk.contextfutures;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;

public final class ContextAwareExecutor implements Executor {

    private final Executor delegate;
    private final List<ContextPropagator<?>> propagators;

    private ContextAwareExecutor(Executor delegate, List<ContextPropagator<?>> propagators) {
        this.delegate = delegate;
        this.propagators = List.copyOf(propagators);
    }

    public static ContextAwareExecutor wrap(Executor delegate, ContextPropagator<?>... propagators) {
        return wrap(delegate, Arrays.asList(propagators));
    }

    public static ContextAwareExecutor wrap(Executor delegate, Iterable<? extends ContextPropagator<?>> propagators) {
        Objects.requireNonNull(delegate, "delegate must not be null");
        Objects.requireNonNull(propagators, "propagators must not be null");
        return new ContextAwareExecutor(delegate, Futures.toList(propagators));
    }

    @Override
    public void execute(Runnable command) {
        ContextSnapshot snapshot = ContextSnapshot.capture(propagators);
        delegate.execute(snapshot.wrap(command));
    }
}
