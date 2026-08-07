package com.guoshengkai.cloudflarefaker.robot;

import com.guoshengkai.cloudflarefaker.robot.screen.ScreenInfo;
import org.junit.jupiter.api.Test;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ComputerCloudflareRobotDriverTest {

    @Test
    void detectTranslatesMatchedCenterFromPositiveMonitorOrigin() {
        BufferedImage target = target();
        ScreenInfo screen = screen(new Rectangle(1920, 100, 240, 180), sourceWithTarget(target, 35, 46));
        ComputerRobot robot = mock(ComputerRobot.class);
        when(robot.getAllScreenInfo()).thenReturn(List.of(screen));
        ComputerCloudflareRobotDriver driver = driver(robot, target);

        RobotDetection detection = driver.detect(0.8);

        assertThat(detection.isMatched()).isTrue();
        assertThat(detection.getX()).isEqualTo(1961);
        assertThat(detection.getY()).isEqualTo(152);
        assertThat(detection.getWidth()).isEqualTo(12);
        assertThat(detection.getHeight()).isEqualTo(12);
        assertThat(detection.getConfidence()).isGreaterThanOrEqualTo(0.8);
        assertThat(detection.getMatchDurationMs()).isNotNegative();
    }

    @Test
    void detectTranslatesMatchedCenterFromNegativeMonitorOriginAndClicksIt() {
        BufferedImage target = target();
        ScreenInfo screen = screen(new Rectangle(-1280, -200, 240, 180), sourceWithTarget(target, 70, 80));
        ComputerRobot robot = mock(ComputerRobot.class);
        when(robot.getAllScreenInfo()).thenReturn(List.of(screen));
        when(robot.moveAndClick(-1204, -114)).thenReturn(new RobotMovement(-1204, -114, 320, 21));
        ComputerCloudflareRobotDriver driver = driver(robot, target);

        RobotDetection detection = driver.detect(0.8);
        RobotMovement movement = driver.click(detection);

        assertThat(detection.getX()).isEqualTo(-1204);
        assertThat(detection.getY()).isEqualTo(-114);
        assertThat(movement).isEqualTo(new RobotMovement(-1204, -114, 320, 21));
        verify(robot).moveAndClick(-1204, -114);
    }

    @Test
    void detectReturnsUnmatchedWhenNoScreenContainsTarget() {
        ComputerRobot robot = mock(ComputerRobot.class);
        when(robot.getAllScreenInfo()).thenReturn(List.of(screen(
                new Rectangle(0, 0, 240, 180), new BufferedImage(240, 180, BufferedImage.TYPE_INT_RGB))));

        assertThat(driver(robot, target()).detect(0.8).isMatched()).isFalse();
    }

    private static ComputerCloudflareRobotDriver driver(ComputerRobot robot, BufferedImage target) {
        CloudflareRobotProperties properties = new CloudflareRobotProperties();
        properties.setMatcherMinScale(1.0);
        properties.setMatcherMaxScale(1.0);
        properties.setMatcherRunnerUpMargin(0.0);
        return new ComputerCloudflareRobotDriver(robot, target, properties);
    }

    private static ScreenInfo screen(Rectangle bounds, BufferedImage screenshot) {
        ScreenInfo screen = new ScreenInfo();
        screen.setBounds(bounds);
        screen.setScreenshot(screenshot);
        return screen;
    }

    private static BufferedImage target() {
        BufferedImage image = new BufferedImage(12, 12, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int red = (x * 31 + y * 17) & 0xff;
                int green = (x * 11 + y * 47) & 0xff;
                int blue = (x * 53 + y * 7) & 0xff;
                image.setRGB(x, y, (red << 16) | (green << 8) | blue);
            }
        }
        return image;
    }

    private static BufferedImage sourceWithTarget(BufferedImage target, int x, int y) {
        BufferedImage source = new BufferedImage(240, 180, BufferedImage.TYPE_INT_RGB);
        source.getGraphics().drawImage(target, x, y, null);
        return source;
    }
}
