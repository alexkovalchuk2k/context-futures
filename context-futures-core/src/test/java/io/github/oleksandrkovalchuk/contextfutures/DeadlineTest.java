package io.github.oleksandrkovalchuk.contextfutures;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class DeadlineTest {

    @Test
    void futureDeadlinesAreNotExpired() {
        Deadline deadline = Deadline.at(Instant.now().plusMillis(200));

        assertFalse(deadline.isExpired());
        assertFalse(deadline.remaining().isNegative());
    }

    @Test
    void pastDeadlinesAreExpired() {
        Deadline deadline = Deadline.at(Instant.now().minusMillis(1));

        assertTrue(deadline.isExpired());
    }

    @Test
    void zeroDurationDeadlinesExpireImmediately() {
        Deadline deadline = Deadline.after(Duration.ZERO);

        assertTrue(deadline.isExpired());
    }
}
