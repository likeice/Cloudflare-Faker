package com.guoshengkai.cloudflarefaker.robot;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "cloudflare.robot")
public class CloudflareRobotProperties {

    private double similarity = 0.8;
    private int scanIntervalMs = 500;
    private String targetImage = "./robot-assets/lab-target.png";

    public double getSimilarity() {
        return similarity;
    }

    public void setSimilarity(double similarity) {
        this.similarity = similarity;
    }

    public int getScanIntervalMs() {
        return scanIntervalMs;
    }

    public void setScanIntervalMs(int scanIntervalMs) {
        this.scanIntervalMs = scanIntervalMs;
    }

    public String getTargetImage() {
        return targetImage;
    }

    public void setTargetImage(String targetImage) {
        this.targetImage = targetImage;
    }
}
