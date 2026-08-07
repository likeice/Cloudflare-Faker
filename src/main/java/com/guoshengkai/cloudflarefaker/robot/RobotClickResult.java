package com.guoshengkai.cloudflarefaker.robot;

public class RobotClickResult {

    private final String attemptId;
    private final boolean matched;
    private final boolean clicked;
    private final Integer x;
    private final Integer y;
    private final String error;
    private final Double confidence;
    private final Long matchDurationMs;
    private final Long movementDurationMs;
    private final Integer pathPoints;

    private RobotClickResult(String attemptId, boolean matched, boolean clicked, Integer x, Integer y,
                             String error, Double confidence, Long matchDurationMs,
                             Long movementDurationMs, Integer pathPoints) {
        this.attemptId = attemptId;
        this.matched = matched;
        this.clicked = clicked;
        this.x = x;
        this.y = y;
        this.error = error;
        this.confidence = confidence;
        this.matchDurationMs = matchDurationMs;
        this.movementDurationMs = movementDurationMs;
        this.pathPoints = pathPoints;
    }

    public static RobotClickResult notMatched(String attemptId) {
        return new RobotClickResult(attemptId, false, false, null, null, null,
                null, null, null, null);
    }

    public static RobotClickResult clicked(String attemptId, RobotDetection detection, RobotMovement movement) {
        return new RobotClickResult(attemptId, true, true, movement.x(), movement.y(), null,
                detection.getConfidence(), detection.getMatchDurationMs(), movement.durationMs(), movement.pathPoints());
    }

    public static RobotClickResult failed(String attemptId, String error) {
        return new RobotClickResult(attemptId, false, false, null, null, error,
                null, null, null, null);
    }

    public String getAttemptId() { return attemptId; }
    public boolean isMatched() { return matched; }
    public boolean isClicked() { return clicked; }
    public Integer getX() { return x; }
    public Integer getY() { return y; }
    public String getError() { return error; }
    public Double getConfidence() { return confidence; }
    public Long getMatchDurationMs() { return matchDurationMs; }
    public Long getMovementDurationMs() { return movementDurationMs; }
    public Integer getPathPoints() { return pathPoints; }
}
