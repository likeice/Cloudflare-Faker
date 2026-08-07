package com.guoshengkai.cloudflarefaker.robot;

public final class RobotDetection {

    private static final RobotDetection UNMATCHED = new RobotDetection(false, null, null, null, null, null, null);

    private final boolean matched;
    private final Integer x;
    private final Integer y;
    private final Integer width;
    private final Integer height;
    private final Double confidence;
    private final Long matchDurationMs;

    private RobotDetection(boolean matched, Integer x, Integer y, Integer width, Integer height,
                           Double confidence, Long matchDurationMs) {
        this.matched = matched;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.confidence = confidence;
        this.matchDurationMs = matchDurationMs;
    }

    public static RobotDetection unmatched() {
        return UNMATCHED;
    }

    public static RobotDetection matched(int x, int y, int width, int height,
                                         double confidence, long matchDurationMs) {
        return new RobotDetection(true, x, y, width, height, confidence, matchDurationMs);
    }

    public boolean isMatched() { return matched; }
    public Integer getX() { return x; }
    public Integer getY() { return y; }
    public Integer getWidth() { return width; }
    public Integer getHeight() { return height; }
    public Double getConfidence() { return confidence; }
    public Long getMatchDurationMs() { return matchDurationMs; }
}
