package com.guoshengkai.cloudflarefaker.robot;

public interface CloudflareRobotDriver {

    RobotDetection detect(double similarity);

    RobotMovement click(RobotDetection detection);

    void sleep(int millis);
}
