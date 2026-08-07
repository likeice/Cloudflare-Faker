package com.guoshengkai.cloudflarefaker.robot;

import java.time.Instant;

public class RobotStatus {

    private final boolean running;
    private final long clickCount;
    private final Instant lastMatchedAt;
    private final String lastError;

    public RobotStatus(boolean running, long clickCount, Instant lastMatchedAt, String lastError) {
        this.running = running;
        this.clickCount = clickCount;
        this.lastMatchedAt = lastMatchedAt;
        this.lastError = lastError;
    }

    public boolean isRunning() {
        return running;
    }

    public long getClickCount() {
        return clickCount;
    }

    public Instant getLastMatchedAt() {
        return lastMatchedAt;
    }

    public String getLastError() {
        return lastError;
    }
}
