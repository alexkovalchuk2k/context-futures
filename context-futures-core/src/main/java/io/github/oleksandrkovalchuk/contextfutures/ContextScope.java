package io.github.oleksandrkovalchuk.contextfutures;

@FunctionalInterface
public interface ContextScope extends AutoCloseable {

    ContextScope NO_OP = () -> {
    };

    @Override
    void close();
}
