package com.guoshengkai.cloudflarefaker.robot.screen;

/** Immutable details of one accepted template match. */
public record ImageMatch(
        int topLeftX,
        int topLeftY,
        double centerX,
        double centerY,
        int width,
        int height,
        double scale,
        double confidence,
        double runnerUpConfidence,
        long elapsedMs) {
}
