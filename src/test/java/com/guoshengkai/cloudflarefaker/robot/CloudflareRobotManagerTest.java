package com.guoshengkai.cloudflarefaker.robot;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class CloudflareRobotManagerTest {

    @Test
    void clickOnceReturnsAttemptMetadataForMatchedChallenge() {
        RobotDetection detection = RobotDetection.matched(100, 200, 40, 20, 0.93, 17);
        FakeRobotDriver driver = new FakeRobotDriver(detection, new RobotMovement(100, 200, 241, 18));
        CloudflareRobotManager manager = new CloudflareRobotManager(driver, new CloudflareRobotProperties());

        RobotClickResult result = manager.clickOnce();

        assertThat(result.getAttemptId()).isNotBlank();
        assertThat(result.isMatched()).isTrue();
        assertThat(result.isClicked()).isTrue();
        assertThat(result.getX()).isEqualTo(100);
        assertThat(result.getY()).isEqualTo(200);
        assertThat(result.getConfidence()).isEqualTo(0.93);
        assertThat(result.getMatchDurationMs()).isEqualTo(17);
        assertThat(result.getMovementDurationMs()).isEqualTo(241);
        assertThat(result.getPathPoints()).isEqualTo(18);
        assertThat(result.getError()).isNull();
        assertThat(driver.clicks.get()).isOne();
        assertThat(manager.status().getClickCount()).isOne();
        assertThat(manager.status().getLastMatchedAt()).isNotNull();
    }

    @Test
    void clickOnceReturnsAttemptIdAndLegacyFieldsWhenUnmatched() {
        CloudflareRobotManager manager = new CloudflareRobotManager(
                new FakeRobotDriver(RobotDetection.unmatched(), null), new CloudflareRobotProperties());

        RobotClickResult result = manager.clickOnce();

        assertThat(result.getAttemptId()).isNotBlank();
        assertThat(result.isMatched()).isFalse();
        assertThat(result.isClicked()).isFalse();
        assertThat(result.getX()).isNull();
        assertThat(result.getY()).isNull();
        assertThat(result.getError()).isNull();
        assertThat(result.getConfidence()).isNull();
        assertThat(result.getMatchDurationMs()).isNull();
        assertThat(result.getMovementDurationMs()).isNull();
        assertThat(result.getPathPoints()).isNull();
    }

    @Test
    void clickOnceReturnsAttemptIdAndLegacyFieldsWhenDriverFails() {
        CloudflareRobotDriver driver = new CloudflareRobotDriver() {
            @Override
            public RobotDetection detect(double similarity) {
                throw new IllegalStateException("capture failed");
            }

            @Override
            public RobotMovement click(RobotDetection detection) {
                throw new AssertionError("must not click");
            }

            @Override
            public void sleep(int millis) {
            }
        };

        RobotClickResult result = new CloudflareRobotManager(driver, new CloudflareRobotProperties()).clickOnce();

        assertThat(result.getAttemptId()).isNotBlank();
        assertThat(result.isMatched()).isFalse();
        assertThat(result.isClicked()).isFalse();
        assertThat(result.getX()).isNull();
        assertThat(result.getY()).isNull();
        assertThat(result.getError()).isEqualTo("capture failed");
    }

    @Test
    void startAndStopUpdateRunningState() {
        CloudflareRobotProperties properties = new CloudflareRobotProperties();
        properties.setScanIntervalMs(10);
        CloudflareRobotManager manager = new CloudflareRobotManager(
                new FakeRobotDriver(RobotDetection.unmatched(), null), properties);

        RobotStatus started = manager.start();
        RobotStatus stopped = manager.stop();

        assertThat(started.isRunning()).isTrue();
        assertThat(stopped.isRunning()).isFalse();
    }

    private static final class FakeRobotDriver implements CloudflareRobotDriver {
        private final RobotDetection detection;
        private final RobotMovement movement;
        private final AtomicInteger clicks = new AtomicInteger();

        private FakeRobotDriver(RobotDetection detection, RobotMovement movement) {
            this.detection = detection;
            this.movement = movement;
        }

        @Override
        public RobotDetection detect(double similarity) {
            return detection;
        }

        @Override
        public RobotMovement click(RobotDetection detection) {
            clicks.incrementAndGet();
            return movement;
        }

        @Override
        public void sleep(int millis) {
        }
    }
}
