package com.guoshengkai.cloudflarefaker.robot.screen;

import com.guoshengkai.cloudflarefaker.robot.CloudflareRobotProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfSystemProperty(named = "matcher.performance.enabled", matches = "true")
class ImageMatcherPerformanceTest {

    @Test
    void coarseToFineMedianIsAtMostSeventyPercentOfLegacyMedian() throws IOException {
        BufferedImage target = ImageIO.read(Path.of("robot-assets", "lab-target.png").toFile());
        CoarseToFineImageMatcher matcher = new CoarseToFineImageMatcher(new CloudflareRobotProperties());
        List<BufferedImage> fixtures = new ArrayList<>();
        int[][] positions = {{80, 90}, {380, 260}, {690, 480}};
        for (int[] position : positions) {
            for (double scale : new double[]{0.80, 1.30}) {
                fixtures.add(CoarseToFineImageMatcherTest.fixture(position[0], position[1],
                        scale, 1.0, 1.0, 4.0, 1702).source());
            }
        }

        for (int pass = 0; pass < 5; pass++) {
            runNew(fixtures, target, matcher);
            runLegacy(fixtures, target);
        }

        List<Long> newTimes = new ArrayList<>();
        List<Long> legacyTimes = new ArrayList<>();
        for (int pass = 0; pass < 20; pass++) {
            newTimes.add(runNew(fixtures, target, matcher));
            legacyTimes.add(runLegacy(fixtures, target));
        }

        double newMedianMs = median(newTimes) / 1_000_000.0;
        double legacyMedianMs = median(legacyTimes) / 1_000_000.0;
        System.out.printf("matcher medians: coarse-to-fine=%.3f ms, legacy=%.3f ms, ratio=%.3f%n",
                newMedianMs, legacyMedianMs, newMedianMs / legacyMedianMs);
        assertThat(newMedianMs).isLessThanOrEqualTo(legacyMedianMs * 0.70);
    }

    private static long runNew(List<BufferedImage> fixtures, BufferedImage target,
                               CoarseToFineImageMatcher matcher) {
        long start = System.nanoTime();
        for (int index = 0; index < fixtures.size(); index++) {
            assertThat(matcher.match(fixtures.get(index), target, 0.8))
                    .as("fixture index=%s position=%s scale=%s", index, index / 2,
                            index % 2 == 0 ? 0.80 : 1.30)
                    .isPresent();
        }
        return System.nanoTime() - start;
    }

    private static long runLegacy(List<BufferedImage> fixtures, BufferedImage target) {
        long start = System.nanoTime();
        for (BufferedImage fixture : fixtures) {
            assertThat(ImageFinder.findImgMultiScale(fixture, target, 0.8)).isNotNull();
        }
        return System.nanoTime() - start;
    }

    private static long median(List<Long> values) {
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        return (sorted.get(9) + sorted.get(10)) / 2;
    }
}
