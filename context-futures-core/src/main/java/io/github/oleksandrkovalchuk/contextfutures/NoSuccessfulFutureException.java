package io.github.oleksandrkovalchuk.contextfutures;

public final class NoSuccessfulFutureException extends RuntimeException {

    public NoSuccessfulFutureException(String message) {
        super(message);
    }
}
