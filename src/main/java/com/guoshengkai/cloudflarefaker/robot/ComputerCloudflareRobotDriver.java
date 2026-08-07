package com.guoshengkai.cloudflarefaker.robot;

import com.guoshengkai.cloudflarefaker.robot.screen.CoarseToFineImageMatcher;
import com.guoshengkai.cloudflarefaker.robot.screen.ImageMatch;
import com.guoshengkai.cloudflarefaker.robot.screen.ScreenInfo;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;

public class ComputerCloudflareRobotDriver implements CloudflareRobotDriver {

    private final ComputerRobot robot;
    private final BufferedImage challengeImage;
    private final CoarseToFineImageMatcher matcher;

    public ComputerCloudflareRobotDriver(TargetImageAsset targetImageAsset, CloudflareRobotProperties properties) {
        this(new ComputerRobot(properties), targetImageAsset.image(), properties);
    }

    public ComputerCloudflareRobotDriver(TargetImageAsset targetImageAsset) {
        this(targetImageAsset, new CloudflareRobotProperties());
    }

    ComputerCloudflareRobotDriver(ComputerRobot robot, TargetImageAsset targetImageAsset) {
        this(robot, targetImageAsset.image(), new CloudflareRobotProperties());
    }

    ComputerCloudflareRobotDriver(ComputerRobot robot, BufferedImage challengeImage) {
        this(robot, challengeImage, new CloudflareRobotProperties());
    }

    ComputerCloudflareRobotDriver(ComputerRobot robot, BufferedImage challengeImage,
                                  CloudflareRobotProperties properties) {
        this.robot = robot;
        this.challengeImage = challengeImage;
        this.matcher = new CoarseToFineImageMatcher(properties);
    }

    @Override
    public RobotDetection detect(double similarity) {
        for (ScreenInfo screen : robot.getAllScreenInfo()) {
            ImageMatch match = matcher.match(screen.getScreenshot(), challengeImage, similarity).orElse(null);
            if (match != null) {
                Rectangle bounds = screen.getBounds();
                int globalX = bounds.x + (int) Math.round(match.centerX());
                int globalY = bounds.y + (int) Math.round(match.centerY());
                return RobotDetection.matched(globalX, globalY, match.width(), match.height(),
                        match.confidence(), match.elapsedMs());
            }
        }
        return RobotDetection.unmatched();
    }

    @Override
    public RobotMovement click(RobotDetection detection) {
        if (!detection.isMatched()) {
            throw new IllegalArgumentException("Cannot click an unmatched detection");
        }
        return robot.moveAndClick(detection.getX(), detection.getY());
    }

    @Override
    public void sleep(int millis) {
        robot.sleep(millis);
    }
}
