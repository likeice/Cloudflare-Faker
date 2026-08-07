package com.guoshengkai.cloudflarefaker.robot.mouse;

/** A screen coordinate paired with milliseconds elapsed since movement began. */
public record MousePathPoint(int x, int y, long elapsedMs) {

    public MousePathPoint {
        if (elapsedMs < 0) {
            throw new IllegalArgumentException("elapsedMs must be nonnegative");
        }
    }
}
