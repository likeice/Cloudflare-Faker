package com.guoshengkai.cloudflarefakerrobot;

import com.guoshengkai.cloudflarefaker.robot.CloudflareRobotManager;
import com.guoshengkai.cloudflarefaker.robot.RobotClickResult;
import com.guoshengkai.cloudflarefaker.robot.RobotStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("robot")
public class RobotController {

    private final CloudflareRobotManager robotManager;

    public RobotController(CloudflareRobotManager robotManager) {
        this.robotManager = robotManager;
    }

    @PostMapping("start")
    public RobotStatus start() {
        return robotManager.start();
    }

    @PostMapping("stop")
    public RobotStatus stop() {
        return robotManager.stop();
    }

    @GetMapping("status")
    public RobotStatus status() {
        return robotManager.status();
    }

    @PostMapping("click-once")
    public RobotClickResult clickOnce() {
        return robotManager.clickOnce();
    }
}
