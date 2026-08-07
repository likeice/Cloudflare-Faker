package com.guoshengkai.cloudflarefaker.robot;

import com.guoshengkai.cloudflarefaker.robot.screen.Position;
import com.guoshengkai.cloudflarefaker.robot.screen.ScreenInfo;
import java.awt.image.BufferedImage;
import java.util.List;

public class ComputerCloudflareRobotDriver implements CloudflareRobotDriver {

    private final ComputerRobot robot;
    private final BufferedImage challengeImage;

    public ComputerCloudflareRobotDriver(TargetImageAsset targetImageAsset) {
        this(new ComputerRobot(), targetImageAsset.image());
    }

    ComputerCloudflareRobotDriver(ComputerRobot robot, TargetImageAsset targetImageAsset) {
        this(robot, targetImageAsset.image());
    }

    ComputerCloudflareRobotDriver(ComputerRobot robot, BufferedImage challengeImage) {
        this.robot = robot;
        this.challengeImage = challengeImage;
    }

    @Override
    public Position findChallengePosition(double similarity) {
        List<ScreenInfo> allScreenInfo = robot.getAllScreenInfo();
        for (ScreenInfo screenInfo : allScreenInfo) {
            Position imgInScreen = screenInfo.findImgInScreen(challengeImage, similarity);
            if (imgInScreen != null) {
                return imgInScreen;
            }
        }
        return null;
    }

    @Override
    public void click(Position position) {
        robot.mouseMove(position.getX(), position.getY());
        robot.sleep((int) (100 + Math.random() * 400));
        robot.mouseClick();
    }

    @Override
    public void sleep(int millis) {
        robot.sleep(millis);
    }
}
