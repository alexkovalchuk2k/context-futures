package io.github.oleksandrkovalchuk.contextfutures;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class OutcomeTest {

    @Test
    void successExposesValueOptional() {
        Outcome<String> outcome = Outcome.success("ok");

        assertTrue(outcome.valueOptional().isPresent());
        assertEquals("ok", outcome.valueOptional().orElseThrow());
        assertTrue(outcome.failureOptional().isEmpty());
    }

    @Test
    void cancelledExposesEmptyOptionals() {
        Outcome<String> outcome = Outcome.cancelled();

        assertTrue(outcome.valueOptional().isEmpty());
        assertTrue(outcome.failureOptional().isEmpty());
        assertTrue(outcome.isCancelled());
    }

    @Test
    void rejectsSuccessOutcomeWithFailure() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Outcome<>(Outcome.Status.SUCCESS, "ok", new IllegalStateException("boom"))
        );

        assertTrue(exception.getMessage().contains("must not have failure"));
    }

    @Test
    void rejectsFailureOutcomeWithValue() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Outcome<>(Outcome.Status.FAILURE, "ok", null)
        );

        assertTrue(exception.getMessage().contains("must not have value"));
    }
}
