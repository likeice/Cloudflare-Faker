package com.guoshengkai.cloudflarefaker.robot;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "cloudflare.robot")
public class CloudflareRobotProperties {

    private double similarity = 0.8;
    private int scanIntervalMs = 500;
    private String targetImage = "./robot-assets/lab-target.png";
    private double matcherMinScale = 0.75;
    private double matcherMaxScale = 1.35;
    private double matcherScaleStep = 0.05;
    private double matcherRunnerUpMargin = 0.04;
    private double matcherCoarseReduction = 0.5;
    private int matcherCoarseCandidates = 24;
    private int matcherRefinementRadius = 8;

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
}
