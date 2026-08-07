package com.guoshengkai.cloudflarefakerrobot;

import com.guoshengkai.cloudflarefaker.robot.CloudflareRobotDriver;
import com.guoshengkai.cloudflarefaker.robot.CloudflareRobotManager;
import com.guoshengkai.cloudflarefaker.robot.CloudflareRobotProperties;
import com.guoshengkai.cloudflarefaker.robot.ComputerCloudflareRobotDriver;
import com.guoshengkai.cloudflarefaker.robot.TargetImageAsset;
import com.guoshengkai.cloudflarefaker.robot.TargetImageLoader;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import java.nio.file.Path;
import java.util.Map;

@SpringBootApplication
@EnableConfigurationProperties(CloudflareRobotProperties.class)
public class RobotServiceApplication {

    public static void main(String[] args) {
        run(args);
    }

    public static void run(String[] args) {
        SpringApplication application = new SpringApplication(RobotServiceApplication.class);
        application.setDefaultProperties(Map.of(
                "spring.application.name", "Cloudflare-Robot-Service"
        ));
        application.run(withDefaultPort(args));
    }

    static String[] withDefaultPort(String[] args) {
        for (String arg : args) {
            if (arg.startsWith("--server.port=")) {
                return args;
            }
        }

        String[] newArgs = new String[args.length + 1];
        System.arraycopy(args, 0, newArgs, 0, args.length);
        newArgs[args.length] = "--server.port=18080";
        return newArgs;
    }

    @Bean
    TargetImageAsset targetImageAsset(CloudflareRobotProperties properties) {
        Path workingDirectory = Path.of(System.getProperty("user.dir"));
        return new TargetImageLoader(workingDirectory).load(properties.getTargetImage());
    }

    @Bean
    CloudflareRobotDriver cloudflareRobotDriver(TargetImageAsset targetImageAsset,
                                                CloudflareRobotProperties properties) {
        return new ComputerCloudflareRobotDriver(targetImageAsset, properties);
    }

    @Bean
    CloudflareRobotManager cloudflareRobotManager(
            CloudflareRobotDriver robotDriver,
            CloudflareRobotProperties properties
    ) {
        return new CloudflareRobotManager(robotDriver, properties);
    }
}
