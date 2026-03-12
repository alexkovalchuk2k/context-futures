package io.github.oleksandrkovalchuk.contextfutures;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;

class FuturesTest {

    @Test
    void allPreservesOrderAndValues() {
        CompletableFuture<String> first = CompletableFuture.completedFuture("alpha");
        CompletableFuture<String> second = CompletableFuture.completedFuture("beta");

        List<String> values = Futures.all(List.of(first, second)).join();

        assertEquals(List.of("alpha", "beta"), values);
    }

    @Test
    void allSettledCapturesSuccessFailureAndCancellation() {
        CompletableFuture<String> success = CompletableFuture.completedFuture("ok");
        CompletableFuture<String> failure = CompletableFuture.failedFuture(new IllegalStateException("boom"));
        CompletableFuture<String> cancelled = new CompletableFuture<>();
        cancelled.cancel(true);

        List<Outcome<String>> outcomes = Futures.allSettled(List.of(success, failure, cancelled)).join();

        assertTrue(outcomes.get(0).isSuccess());
        assertEquals("ok", outcomes.get(0).value());
        assertTrue(outcomes.get(1).isFailure());
        assertInstanceOf(IllegalStateException.class, outcomes.get(1).failure());
        assertTrue(outcomes.get(2).isCancelled());
    }

    @Test
    void firstSuccessIgnoresFailuresAndCancelsLosers() {
        CompletableFuture<String> firstFailure = CompletableFuture.failedFuture(new IllegalArgumentException("nope"));
        CompletableFuture<String> winner = new CompletableFuture<>();
        CompletableFuture<String> loser = new CompletableFuture<>();

        CompletableFuture<String> result = Futures.firstSuccess(List.of(firstFailure, winner, loser));
        winner.complete("value");

        assertEquals("value", result.join());
        assertTrue(loser.isCancelled());
    }

    @Test
    void firstSuccessFailsWhenEveryStageFails() {
        CompletableFuture<String> first = CompletableFuture.failedFuture(new IllegalArgumentException("bad"));
        CompletableFuture<String> second = CompletableFuture.failedFuture(new IllegalStateException("worse"));

        CompletionException exception =
                assertThrows(CompletionException.class, () -> Futures.firstSuccess(List.of(first, second)).join());

        NoSuccessfulFutureException cause = assertInstanceOf(NoSuccessfulFutureException.class, exception.getCause());
        assertEquals(2, cause.getSuppressed().length);
    }

    @Test
    void deadlineCancelsPendingWork() {
        CompletableFuture<String> pending = new CompletableFuture<>();

        CompletionException exception = assertThrows(
                CompletionException.class,
                () -> Futures.firstSuccess(List.of(pending), Deadline.after(Duration.ofMillis(25))).join()
        );

        assertInstanceOf(TimeoutException.class, exception.getCause());
        assertTrue(pending.isCancelled());
    }

    @Test
    void emptyAllReturnsEmptyList() {
        assertTrue(Futures.all(List.<CompletableFuture<String>>of()).join().isEmpty());
        assertTrue(Futures.allSettled(List.<CompletableFuture<String>>of()).join().isEmpty());
    }

    @Test
    void emptyFirstSuccessIsRejected() {
        IllegalArgumentException exception =
                assertThrows(IllegalArgumentException.class, () -> Futures.firstSuccess(List.of()));

        assertTrue(exception.getMessage().contains("must not be empty"));
    }

    @Test
    void allPropagatesUnderlyingFailure() {
        CompletableFuture<String> failed = CompletableFuture.failedFuture(new IllegalStateException("boom"));

        CompletionException exception =
                assertThrows(CompletionException.class, () -> Futures.all(List.of(failed)).join());

        assertInstanceOf(IllegalStateException.class, exception.getCause());
    }

    @Test
    void timedOutAllSettledCancelsPendingStages() {
        CompletableFuture<String> pending = new CompletableFuture<>();

        CompletionException exception = assertThrows(
                CompletionException.class,
                () -> Futures.allSettled(List.of(pending), Deadline.after(Duration.ofMillis(25))).join()
        );

        assertInstanceOf(TimeoutException.class, exception.getCause());
        assertTrue(pending.isCancelled());
    }
}
