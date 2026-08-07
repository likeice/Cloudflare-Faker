package com.guoshengkai.cloudflarefaker.robot;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public class CloudflareRobotManager {

    private static final Logger log = LoggerFactory.getLogger(CloudflareRobotManager.class);

    private final CloudflareRobotDriver robotDriver;
    private final CloudflareRobotProperties properties;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicLong clickCount = new AtomicLong(0);

    private volatile Thread workerThread;
    private volatile Instant lastMatchedAt;
    private volatile String lastError;

    public CloudflareRobotManager(CloudflareRobotDriver robotDriver, CloudflareRobotProperties properties) {
        this.robotDriver = robotDriver;
        this.properties = properties;
    }

    public RobotStatus start() {
        if (running.compareAndSet(false, true)) {
            workerThread = Thread.startVirtualThread(this::runLoop);
        }
        return status();
    }

    public RobotStatus stop() {
        running.set(false);
        Thread currentWorker = workerThread;
        if (currentWorker != null) {
            currentWorker.interrupt();
        }
        return status();
    }

    public RobotClickResult clickOnce() {
        String attemptId = UUID.randomUUID().toString();
        try {
            RobotDetection detection = robotDriver.detect(properties.getSimilarity());
            if (!detection.isMatched()) {
                return RobotClickResult.notMatched(attemptId);
            }

            RobotMovement movement = robotDriver.click(detection);
            lastMatchedAt = Instant.now();
            clickCount.incrementAndGet();
            lastError = null;
            return RobotClickResult.clicked(attemptId, detection, movement);
        } catch (Exception e) {
            lastError = e.getMessage();
            log.error("Cloudflare robot click failed", e);
            return RobotClickResult.failed(attemptId, e.getMessage());
        }
    }

    public RobotStatus status() {
        return new RobotStatus(running.get(), clickCount.get(), lastMatchedAt, lastError);
    }

    @PreDestroy
    public void destroy() {
        stop();
    }

    private void runLoop() {
        while (running.get()) {
            clickOnce();
            if (!running.get()) {
                return;
            }
            try {
                robotDriver.sleep(properties.getScanIntervalMs());
            } catch (Exception e) {
                if (running.get()) {
                    lastError = e.getMessage();
                    log.error("Cloudflare robot sleep failed", e);
                }
                return;
            }
        }
    }
}
