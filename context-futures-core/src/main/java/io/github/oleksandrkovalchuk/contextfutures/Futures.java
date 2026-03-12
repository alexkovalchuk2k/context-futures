package io.github.oleksandrkovalchuk.contextfutures;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class Futures {

    private Futures() {
    }

    public static <T> CompletableFuture<List<T>> all(Collection<? extends CompletionStage<? extends T>> stages) {
        return all(stages, null);
    }

    public static <T> CompletableFuture<List<T>> all(
            Collection<? extends CompletionStage<? extends T>> stages,
            Deadline deadline
    ) {
        List<CompletableFuture<? extends T>> futures = toCompletableFutures(stages);
        if (futures.isEmpty()) {
            return CompletableFuture.completedFuture(List.of());
        }
        CompletableFuture<Void> all = CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
        CompletableFuture<List<T>> collected = all.thenApply(ignored -> {
            List<T> values = new ArrayList<>(futures.size());
            for (CompletableFuture<? extends T> future : futures) {
                values.add(future.join());
            }
            return Collections.unmodifiableList(values);
        });
        return applyDeadline(collected, futures, deadline);
    }

    public static <T> CompletableFuture<List<Outcome<T>>> allSettled(Collection<? extends CompletionStage<? extends T>> stages) {
        return allSettled(stages, null);
    }

    public static <T> CompletableFuture<List<Outcome<T>>> allSettled(
            Collection<? extends CompletionStage<? extends T>> stages,
            Deadline deadline
    ) {
        List<CompletableFuture<? extends T>> futures = toCompletableFutures(stages);
        if (futures.isEmpty()) {
            return CompletableFuture.completedFuture(List.of());
        }

        List<CompletableFuture<Outcome<T>>> handled = new ArrayList<>(futures.size());
        for (CompletableFuture<? extends T> future : futures) {
            handled.add(future.handle((value, failure) -> toOutcome(value, failure)));
        }

        CompletableFuture<List<Outcome<T>>> settled = all(new ArrayList<>(handled)).thenApply(Collections::unmodifiableList);
        return applyDeadline(settled, futures, deadline);
    }

    public static <T> CompletableFuture<T> firstSuccess(Collection<? extends CompletionStage<? extends T>> stages) {
        return firstSuccess(stages, null);
    }

    public static <T> CompletableFuture<T> firstSuccess(
            Collection<? extends CompletionStage<? extends T>> stages,
            Deadline deadline
    ) {
        List<CompletableFuture<? extends T>> futures = toCompletableFutures(stages);
        if (futures.isEmpty()) {
            throw new IllegalArgumentException("stages must not be empty");
        }

        CompletableFuture<T> result = new CompletableFuture<>();
        AtomicInteger remaining = new AtomicInteger(futures.size());
        List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());
        AtomicBoolean finished = new AtomicBoolean(false);

        for (CompletableFuture<? extends T> future : futures) {
            future.whenComplete((value, failure) -> {
                if (failure == null) {
                    if (finished.compareAndSet(false, true)) {
                        result.complete(value);
                        cancelOthers(futures, future);
                    }
                    return;
                }

                failures.add(unwrap(failure));
                if (remaining.decrementAndGet() == 0 && finished.compareAndSet(false, true)) {
                    NoSuccessfulFutureException exception =
                            new NoSuccessfulFutureException("No future completed successfully");
                    for (Throwable cause : failures) {
                        exception.addSuppressed(cause);
                    }
                    result.completeExceptionally(exception);
                }
            });
        }

        return applyDeadline(result, futures, deadline);
    }

    static <T> List<T> toList(Iterable<? extends T> iterable) {
        Objects.requireNonNull(iterable, "iterable must not be null");
        List<T> values = new ArrayList<>();
        for (T value : iterable) {
            values.add(Objects.requireNonNull(value, "iterable must not contain null"));
        }
        return values;
    }

    private static <T> List<CompletableFuture<? extends T>> toCompletableFutures(
            Collection<? extends CompletionStage<? extends T>> stages
    ) {
        Objects.requireNonNull(stages, "stages must not be null");
        List<CompletableFuture<? extends T>> futures = new ArrayList<>(stages.size());
        for (CompletionStage<? extends T> stage : stages) {
            Objects.requireNonNull(stage, "stages must not contain null");
            futures.add(stage.toCompletableFuture());
        }
        return futures;
    }

    private static <T> CompletableFuture<T> applyDeadline(
            CompletableFuture<T> target,
            List<? extends CompletableFuture<?>> futures,
            Deadline deadline
    ) {
        if (deadline == null) {
            return target;
        }
        Duration remaining = deadline.remaining();
        if (remaining.isZero() || remaining.isNegative()) {
            cancelAll(futures);
            CompletableFuture<T> expired = new CompletableFuture<>();
            expired.completeExceptionally(new TimeoutException("Deadline exceeded"));
            return expired;
        }

        CompletableFuture<T> bounded = new CompletableFuture<>();
        AtomicBoolean resolved = new AtomicBoolean(false);

        target.whenComplete((value, failure) -> {
            if (!resolved.compareAndSet(false, true)) {
                return;
            }
            if (failure == null) {
                bounded.complete(value);
            } else {
                bounded.completeExceptionally(unwrap(failure));
            }
        });

        CompletableFuture.delayedExecutor(remaining.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS)
                .execute(() -> {
                    if (!resolved.compareAndSet(false, true)) {
                        return;
                    }
                    cancelAll(futures);
                    target.cancel(true);
                    bounded.completeExceptionally(new TimeoutException("Deadline exceeded"));
                });

        return bounded;
    }

    private static <T> Outcome<T> toOutcome(T value, Throwable failure) {
        if (failure == null) {
            return Outcome.success(value);
        }
        Throwable unwrapped = unwrap(failure);
        if (unwrapped instanceof CancellationException) {
            return Outcome.cancelled();
        }
        return Outcome.failure(unwrapped);
    }

    private static Throwable unwrap(Throwable throwable) {
        Throwable current = throwable;
        while (current instanceof CompletionException completionException && completionException.getCause() != null) {
            current = completionException.getCause();
        }
        return current;
    }

    private static void cancelOthers(List<? extends CompletableFuture<?>> futures, CompletableFuture<?> winner) {
        for (CompletableFuture<?> future : futures) {
            if (future != winner && !future.isDone()) {
                future.cancel(true);
            }
        }
    }

    private static void cancelAll(List<? extends CompletableFuture<?>> futures) {
        for (CompletableFuture<?> future : futures) {
            if (!future.isDone()) {
                future.cancel(true);
            }
        }
    }
}
