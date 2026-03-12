package io.github.oleksandrkovalchuk.contextfutures;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public record Deadline(Instant instant) {

    public Deadline {
        Objects.requireNonNull(instant, "instant must not be null");
    }

    public static Deadline after(Duration duration) {
        Objects.requireNonNull(duration, "duration must not be null");
        return new Deadline(Instant.now().plus(duration));
    }

    public static Deadline at(Instant instant) {
        return new Deadline(instant);
    }

    public Duration remaining() {
        return Duration.between(Instant.now(), instant);
    }

    public boolean isExpired() {
        Duration remaining = remaining();
        return remaining.isZero() || remaining.isNegative();
    }
}
