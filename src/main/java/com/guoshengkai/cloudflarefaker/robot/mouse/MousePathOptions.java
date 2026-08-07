package com.guoshengkai.cloudflarefaker.robot.mouse;

import java.awt.Rectangle;
import java.util.Objects;
import java.util.random.RandomGenerator;

/** Immutable configuration for generating mouse paths. */
public final class MousePathOptions {

    private final long requestedDurationMs;
    private final long schedulerTickMs;
    private final int minPointCount;
    private final int maxPointCount;
    private final double maxPerturbation;
    private final Rectangle desktopBounds;
    private final long seed;

    public MousePathOptions(long requestedDurationMs, long schedulerTickMs,
                            int minPointCount, int maxPointCount, double maxPerturbation,
                            Rectangle desktopBounds, RandomGenerator randomGenerator) {
        if (requestedDurationMs <= 0) {
            throw new IllegalArgumentException("requestedDurationMs must be positive");
        }
        if (schedulerTickMs <= 0) {
            throw new IllegalArgumentException("schedulerTickMs must be positive");
        }
        if (minPointCount < 2) {
            throw new IllegalArgumentException("minPointCount must be at least two");
        }
        if (maxPointCount < minPointCount) {
            throw new IllegalArgumentException("maxPointCount must not be less than minPointCount");
        }
        if (requestedDurationMs / schedulerTickMs < minPointCount - 1L) {
            throw new IllegalArgumentException(
                    "minPointCount cannot be scheduled within requestedDurationMs");
        }
        if (!Double.isFinite(maxPerturbation) || maxPerturbation < 0.0) {
            throw new IllegalArgumentException("maxPerturbation must be finite and nonnegative");
        }
        Objects.requireNonNull(desktopBounds, "desktopBounds");
        if (desktopBounds.width <= 0 || desktopBounds.height <= 0) {
            throw new IllegalArgumentException("desktopBounds must have positive dimensions");
        }

        this.requestedDurationMs = requestedDurationMs;
        this.schedulerTickMs = schedulerTickMs;
        this.minPointCount = minPointCount;
        this.maxPointCount = maxPointCount;
        this.maxPerturbation = maxPerturbation;
        this.desktopBounds = new Rectangle(desktopBounds);
        this.seed = Objects.requireNonNull(randomGenerator, "randomGenerator").nextLong();
    }

    public long requestedDurationMs() {
        return requestedDurationMs;
    }

    public long schedulerTickMs() {
        return schedulerTickMs;
    }

    public int minPointCount() {
        return minPointCount;
    }

    public int maxPointCount() {
        return maxPointCount;
    }

    public double maxPerturbation() {
        return maxPerturbation;
    }

    public Rectangle desktopBounds() {
        return new Rectangle(desktopBounds);
    }

    long seed() {
        return seed;
    }
}
