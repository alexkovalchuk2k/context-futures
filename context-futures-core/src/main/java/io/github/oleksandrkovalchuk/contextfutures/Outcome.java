package io.github.oleksandrkovalchuk.contextfutures;

import java.util.Objects;
import java.util.Optional;

public record Outcome<T>(Status status, T value, Throwable failure) {

    public Outcome {
        Objects.requireNonNull(status, "status must not be null");
        if (status == Status.SUCCESS && failure != null) {
            throw new IllegalArgumentException("success outcome must not have failure");
        }
        if (status != Status.SUCCESS && value != null) {
            throw new IllegalArgumentException("non-success outcome must not have value");
        }
    }

    public static <T> Outcome<T> success(T value) {
        return new Outcome<>(Status.SUCCESS, value, null);
    }

    public static <T> Outcome<T> failure(Throwable failure) {
        return new Outcome<>(Status.FAILURE, null, Objects.requireNonNull(failure, "failure must not be null"));
    }

    public static <T> Outcome<T> cancelled() {
        return new Outcome<>(Status.CANCELLED, null, null);
    }

    public boolean isSuccess() {
        return status == Status.SUCCESS;
    }

    public boolean isFailure() {
        return status == Status.FAILURE;
    }

    public boolean isCancelled() {
        return status == Status.CANCELLED;
    }

    public Optional<T> valueOptional() {
        return Optional.ofNullable(value);
    }

    public Optional<Throwable> failureOptional() {
        return Optional.ofNullable(failure);
    }

    public enum Status {
        SUCCESS,
        FAILURE,
        CANCELLED
    }
}
