package com.guoshengkai.cloudflarefaker.robot;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CloudflareRobotPropertiesTest {

    @Test
    void defaultsCoverRetinaLabTargetsWithoutDroppingStrongCandidates() {
        CloudflareRobotProperties properties = new CloudflareRobotProperties();

        assertEquals(0.70, properties.getSimilarity());
        assertEquals(2.4, properties.getMatcherMaxScale());
        assertEquals(0.02, properties.getMatcherRunnerUpMargin());
        assertEquals(200, properties.getMatcherCoarseCandidates());
    }
}
