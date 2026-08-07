package com.guoshengkai.cloudflarefaker.robot;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "cloudflare.robot")
public class CloudflareRobotProperties {

    private double similarity = 0.70;
    private int scanIntervalMs = 500;
    private String targetImage = "./robot-assets/lab-target.png";
    private double matcherMinScale = 0.75;
    private double matcherMaxScale = 2.4;
    private double matcherScaleStep = 0.05;
    private double matcherRunnerUpMargin = 0.02;
    private double matcherCoarseReduction = 0.5;
    private int matcherCoarseCandidates = 200;
    private int matcherRefinementRadius = 8;
    private long movementMinDurationMs = 120;
    private long movementMaxDurationMs = 600;
    private double movementMsPerPixel = 0.55;
    private long movementTickMs = 10;
    private int movementMinPointCount = 4;
    private int movementMaxPointCount = 40;
    private double movementMaxPerturbation = 6.0;
    private int preClickDelayMs = 100;
    private int postClickRetreatMinPixels = 80;
    private int postClickRetreatMaxPixels = 220;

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

    public double getMatcherMinScale() {
        return matcherMinScale;
    }

    public void setMatcherMinScale(double matcherMinScale) {
        this.matcherMinScale = matcherMinScale;
    }

    public double getMatcherMaxScale() {
        return matcherMaxScale;
    }

    public void setMatcherMaxScale(double matcherMaxScale) {
        this.matcherMaxScale = matcherMaxScale;
    }

    public double getMatcherScaleStep() {
        return matcherScaleStep;
    }

    public void setMatcherScaleStep(double matcherScaleStep) {
        this.matcherScaleStep = matcherScaleStep;
    }

    public double getMatcherRunnerUpMargin() {
        return matcherRunnerUpMargin;
    }

    public void setMatcherRunnerUpMargin(double matcherRunnerUpMargin) {
        this.matcherRunnerUpMargin = matcherRunnerUpMargin;
    }

    public double getMatcherCoarseReduction() {
        return matcherCoarseReduction;
    }

    public void setMatcherCoarseReduction(double matcherCoarseReduction) {
        this.matcherCoarseReduction = matcherCoarseReduction;
    }

    public int getMatcherCoarseCandidates() {
        return matcherCoarseCandidates;
    }

    public void setMatcherCoarseCandidates(int matcherCoarseCandidates) {
        this.matcherCoarseCandidates = matcherCoarseCandidates;
    }

    public int getMatcherRefinementRadius() {
        return matcherRefinementRadius;
    }

    public void setMatcherRefinementRadius(int matcherRefinementRadius) {
        this.matcherRefinementRadius = matcherRefinementRadius;
    }

    public long getMovementMinDurationMs() { return movementMinDurationMs; }
    public void setMovementMinDurationMs(long value) { movementMinDurationMs = value; }
    public long getMovementMaxDurationMs() { return movementMaxDurationMs; }
    public void setMovementMaxDurationMs(long value) { movementMaxDurationMs = value; }
    public double getMovementMsPerPixel() { return movementMsPerPixel; }
    public void setMovementMsPerPixel(double value) { movementMsPerPixel = value; }
    public long getMovementTickMs() { return movementTickMs; }
    public void setMovementTickMs(long value) { movementTickMs = value; }
    public int getMovementMinPointCount() { return movementMinPointCount; }
    public void setMovementMinPointCount(int value) { movementMinPointCount = value; }
    public int getMovementMaxPointCount() { return movementMaxPointCount; }
    public void setMovementMaxPointCount(int value) { movementMaxPointCount = value; }
    public double getMovementMaxPerturbation() { return movementMaxPerturbation; }
    public void setMovementMaxPerturbation(double value) { movementMaxPerturbation = value; }
    public int getPreClickDelayMs() { return preClickDelayMs; }
    public void setPreClickDelayMs(int value) { preClickDelayMs = value; }
    public int getPostClickRetreatMinPixels() { return postClickRetreatMinPixels; }
    public void setPostClickRetreatMinPixels(int value) { postClickRetreatMinPixels = value; }
    public int getPostClickRetreatMaxPixels() { return postClickRetreatMaxPixels; }
    public void setPostClickRetreatMaxPixels(int value) { postClickRetreatMaxPixels = value; }
}
