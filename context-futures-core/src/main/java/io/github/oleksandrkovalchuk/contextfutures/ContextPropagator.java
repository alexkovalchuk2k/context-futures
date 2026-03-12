package io.github.oleksandrkovalchuk.contextfutures;

/**
 * Captures the current state of a context carrier and restores it around async execution.
 *
 * @param <T> captured context type
 */
public interface ContextPropagator<T> {

    T capture();

    ContextScope install(T capturedContext);
}
