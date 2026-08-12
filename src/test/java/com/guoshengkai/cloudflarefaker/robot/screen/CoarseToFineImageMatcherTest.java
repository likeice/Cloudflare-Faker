package com.guoshengkai.cloudflarefaker.robot.screen;

import com.guoshengkai.cloudflarefaker.robot.CloudflareRobotProperties;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.bytedeco.opencv.opencv_core.Mat;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.IOException;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.bytedeco.opencv.global.opencv_core.CV_8UC1;
import static org.bytedeco.opencv.global.opencv_core.CV_8UC2;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CoarseToFineImageMatcherTest {

    private static final int WIDTH = 800;
    private static final int HEIGHT = 600;
    private static final int[][] POSITIONS = {{80, 90}, {380, 260}, {690, 480}};
    private static final long[] SEEDS = {1701, 1702, 1703};
    private static final double[] SCALES = {0.75, 0.80, 0.85, 0.90, 0.95, 1.00, 1.05,
            1.10, 1.15, 1.20, 1.25, 1.30, 1.35};
    private static final double[] BRIGHTNESS = {0.75, 1.0, 1.25};
    private static final double[] CONTRAST = {0.8, 1.0, 1.2};
    private static final double[] NOISE_SIGMA = {0.0, 4.0, 8.0};
    private static final long NOISE_SEED_MASK = 0x9e3779b97f4a7c15L;

    private static BufferedImage target;
    private static CoarseToFineImageMatcher matcher;
    private static List<FixtureSpec> allSpecs;
    private static Map<Long, byte[]> backgrounds;
    private static Map<NoiseKey, byte[]> noise;
    private static Map<TargetKey, TargetPixels> targets;

    @BeforeAll
    static void setUp() throws IOException {
        initializeFixtureCaches();
        matcher = new CoarseToFineImageMatcher(new CloudflareRobotProperties());
    }

    private static synchronized void initializeFixtureCaches() throws IOException {
        if (targets != null) {
            return;
        }
        target = ImageIO.read(Path.of("robot-assets", "lab-target.png").toFile());
        backgrounds = new ConcurrentHashMap<>(Arrays.stream(SEEDS).boxed().collect(Collectors.toMap(
                seed -> seed, CoarseToFineImageMatcherTest::createBackgroundBytes)));
        Map<NoiseKey, byte[]> noiseCache = new ConcurrentHashMap<>();
        for (long seed : SEEDS) {
            for (double sigma : NOISE_SIGMA) {
                noiseCache.put(new NoiseKey(seed, sigma), createNoise(seed, sigma));
            }
        }
        noise = noiseCache;
        Map<TargetKey, TargetPixels> targetCache = new ConcurrentHashMap<>();
        for (double scale : SCALES) {
            for (double brightness : BRIGHTNESS) {
                for (double contrast : CONTRAST) {
                    TargetKey key = new TargetKey(scale, brightness, contrast);
                    targetCache.put(key, createTargetPixels(key));
                }
            }
        }
        targets = targetCache;
        List<FixtureSpec> specs = new ArrayList<>(1053);
        for (int position = 0; position < POSITIONS.length; position++) {
            for (double scale : SCALES) {
                for (double brightness : BRIGHTNESS) {
                    for (double contrast : CONTRAST) {
                        for (double sigma : NOISE_SIGMA) {
                            specs.add(new FixtureSpec(position, scale, brightness, contrast, sigma));
                        }
                    }
                }
            }
        }
        allSpecs = List.copyOf(specs);
    }

    @Test
    @Order(1)
    void releasesSourceGrayWhenTargetConversionThrows() {
        Mat sourceGray = new Mat(2, 2, CV_8UC1);
        AtomicInteger conversions = new AtomicInteger();
        CoarseToFineImageMatcher failingMatcher = new CoarseToFineImageMatcher(
                new CloudflareRobotProperties(), image -> {
                    if (conversions.getAndIncrement() == 0) {
                        return sourceGray;
                    }
                    throw new IllegalStateException("target conversion failed");
                });

        try {
            assertThatThrownBy(() -> failingMatcher.match(
                    new BufferedImage(2, 2, BufferedImage.TYPE_3BYTE_BGR),
                    new BufferedImage(2, 2, BufferedImage.TYPE_3BYTE_BGR), 0.8))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("target conversion failed");
            assertThat(sourceGray.empty()).isTrue();
            assertThat(conversions).hasValue(2);
        } finally {
            if (!sourceGray.empty()) {
                sourceGray.release();
            }
        }
    }

    @Test
    void releasesSourceAndTargetGrayAfterSuccessfulAttempt() {
        Mat sourceGray = new Mat(100, 100, CV_8UC1);
        Mat targetGray = new Mat(10, 10, CV_8UC1);
        AtomicInteger conversions = new AtomicInteger();
        CoarseToFineImageMatcher releaseMatcher = new CoarseToFineImageMatcher(
                new CloudflareRobotProperties(), image -> conversions.getAndIncrement() == 0
                        ? sourceGray : targetGray);

        releaseMatcher.match(new BufferedImage(2, 2, BufferedImage.TYPE_3BYTE_BGR),
                new BufferedImage(2, 2, BufferedImage.TYPE_3BYTE_BGR), 0.8);

        assertThat(sourceGray.empty()).isTrue();
        assertThat(targetGray.empty()).isTrue();
        assertThat(conversions).hasValue(2);
    }

    @Test
    void releasesSourceAndTargetGrayWhenNativeMatchingThrows() {
        Mat sourceGray = new Mat(100, 100, CV_8UC1);
        Mat targetGray = new Mat(10, 10, CV_8UC2);
        AtomicInteger conversions = new AtomicInteger();
        CoarseToFineImageMatcher failingMatcher = new CoarseToFineImageMatcher(
                new CloudflareRobotProperties(), image -> conversions.getAndIncrement() == 0
                        ? sourceGray : targetGray);

        assertThatThrownBy(() -> failingMatcher.match(
                new BufferedImage(2, 2, BufferedImage.TYPE_3BYTE_BGR),
                new BufferedImage(2, 2, BufferedImage.TYPE_3BYTE_BGR), 0.8))
                .isInstanceOf(RuntimeException.class);
        assertThat(sourceGray.empty()).isTrue();
        assertThat(targetGray.empty()).isTrue();
        assertThat(conversions).hasValue(2);
    }

    @Test
    void matchesSingleScaleWhoseLatticeIsRelativeToMinimum() {
        CloudflareRobotProperties properties = new CloudflareRobotProperties();
        properties.setMatcherMinScale(0.77);
        properties.setMatcherMaxScale(0.77);
        properties.setMatcherScaleStep(0.05);
        CoarseToFineImageMatcher singleScaleMatcher = new CoarseToFineImageMatcher(properties);
        Fixture fixture = fixture(380, 260, 0.77, 1.0, 1.0, 4.0, 1702);

        assertThat(singleScaleMatcher.match(fixture.source(), target, 0.8))
                .hasValueSatisfying(match -> {
                    assertThat(match.scale()).isEqualTo(0.77);
                    assertThat(Math.hypot(match.centerX() - fixture.centerX(),
                            match.centerY() - fixture.centerY())).isLessThanOrEqualTo(3.0);
                });
    }

    @Test
    void rejectsNonFiniteAndOutOfRangeMatcherConfiguration() {
        List<Consumer<CloudflareRobotProperties>> invalid = List.of(
                properties -> properties.setMatcherMinScale(Double.NaN),
                properties -> properties.setMatcherMinScale(Double.POSITIVE_INFINITY),
                properties -> properties.setMatcherMinScale(0.0),
                properties -> properties.setMatcherMaxScale(Double.NaN),
                properties -> properties.setMatcherMaxScale(Double.NEGATIVE_INFINITY),
                properties -> properties.setMatcherMaxScale(0.40),
                properties -> properties.setMatcherScaleStep(Double.NaN),
                properties -> properties.setMatcherScaleStep(Double.POSITIVE_INFINITY),
                properties -> properties.setMatcherScaleStep(0.0),
                properties -> properties.setMatcherRunnerUpMargin(Double.NaN),
                properties -> properties.setMatcherRunnerUpMargin(Double.POSITIVE_INFINITY),
                properties -> properties.setMatcherRunnerUpMargin(-0.01),
                properties -> properties.setMatcherCoarseReduction(Double.NaN),
                properties -> properties.setMatcherCoarseReduction(Double.POSITIVE_INFINITY));

        for (Consumer<CloudflareRobotProperties> mutation : invalid) {
            CloudflareRobotProperties properties = new CloudflareRobotProperties();
            mutation.accept(properties);
            assertThatThrownBy(() -> new CoarseToFineImageMatcher(properties))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void rejectsNonFiniteAndOutOfRangeThresholds() {
        BufferedImage image = new BufferedImage(10, 10, BufferedImage.TYPE_3BYTE_BGR);
        for (double threshold : new double[]{Double.NaN, Double.NEGATIVE_INFINITY,
                Double.POSITIVE_INFINITY, -0.01, 1.01}) {
            assertThatThrownBy(() -> matcher.match(image, image, threshold))
                    .as("threshold=%s", threshold)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void supportsParallelInvocationsOnIndependentImages() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(6);
        try {
            List<Future<Optional<ImageMatch>>> futures = new ArrayList<>();
            for (int index = 0; index < 12; index++) {
                int fixtureIndex = index;
                futures.add(executor.submit(() -> {
                    int[] position = POSITIONS[fixtureIndex % POSITIONS.length];
                    double scale = fixtureIndex % 2 == 0 ? 0.80 : 1.30;
                    Fixture fixture = fixture(position[0], position[1], scale,
                            1.0, 1.0, 4.0, SEEDS[fixtureIndex % SEEDS.length]);
                    return matcher.match(fixture.source(), target, 0.8);
                }));
            }
            for (Future<Optional<ImageMatch>> future : futures) {
                assertThat(future.get()).isPresent();
            }
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void legacyMultiScaleMatchingDoesNotWriteToStdout() {
        Fixture fixture = fixture(380, 260, 0.80, 1.0, 1.0, 4.0, 1702);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream original = System.out;
        try (PrintStream captured = new PrintStream(output)) {
            System.setOut(captured);
            assertThat(ImageFinder.findImgMultiScale(fixture.source(), target, 0.8)).isNotNull();
        } finally {
            System.setOut(original);
        }
        assertThat(output).hasToString("");
    }

    @Test
    @Order(2)
    void representativeBoundaryFixturesMatchWithinThreePixels() {
        List<FixtureSpec> representative = allSpecs.stream()
                .filter(spec -> (spec.scale() == 0.75 || spec.scale() == 1.0 || spec.scale() == 1.35)
                        && (spec.brightness() == 0.75 || spec.brightness() == 1.25)
                        && (spec.contrast() == 0.8 || spec.contrast() == 1.2)
                        && spec.sigma() == 8.0)
                .toList();
        Evaluation evaluation = evaluate(representative);
        assertThat(evaluation.badCenters()).as(evaluation.diagnostics()).isEmpty();
        assertThat(evaluation.accepted()).as(evaluation.diagnostics())
                .isGreaterThanOrEqualTo((int) Math.ceil(representative.size() * 0.95));
    }

    @Test
    @Order(3)
    void acceptsAtLeastNinetyFivePercentOfAllPositiveFixturesWithinThreePixels() {
        Evaluation evaluation = evaluate(allSpecs);

        System.out.printf("positive fixtures: accepted=%d/%d elapsed=%d ms%n",
                evaluation.accepted(), allSpecs.size(), evaluation.elapsedMs());
        assertThat(allSpecs).hasSize(1053);
        assertThat(evaluation.badCenters()).as(evaluation.diagnostics()).isEmpty();
        assertThat(evaluation.accepted()).as(evaluation.diagnostics()).isGreaterThanOrEqualTo(1001);
    }

    @Test
    @Order(4)
    void rejectsTargetFreeFixtures() {
        for (long seed : SEEDS) {
            assertThat(matcher.match(image(backgrounds.get(seed)), target, 0.8))
                    .as("seed=%s", seed).isEmpty();
        }
    }

    @Test
    @Order(5)
    void rejectsTwoSimilarlyScoredNonOverlappingTargets() {
        TargetPixels targetPixels = targets.get(new TargetKey(1.0, 1.0, 1.0));
        for (long seed : SEEDS) {
            byte[] pixels = backgrounds.get(seed).clone();
            overlay(pixels, targetPixels, 100, 110);
            overlay(pixels, targetPixels, 610, 420);
            assertThat(matcher.match(image(pixels), target, 0.8)).as("seed=%s", seed).isEmpty();
        }
    }

    static Fixture fixture(int centerX, int centerY, double scale, double brightness,
                           double contrast, double sigma, long seed) {
        if (targets == null) {
            try {
                initializeFixtureCaches();
            } catch (IOException exception) {
                throw new IllegalStateException("Could not initialize fixture caches", exception);
            }
        }
        TargetKey key = new TargetKey(scale, brightness, contrast);
        TargetPixels targetPixels = targets.computeIfAbsent(key,
                ignored -> createTargetPixels(key));
        byte[] pixels = backgrounds.computeIfAbsent(seed,
                CoarseToFineImageMatcherTest::createBackgroundBytes).clone();
        overlay(pixels, targetPixels, centerX, centerY);
        applyNoise(pixels, noise.computeIfAbsent(new NoiseKey(seed, sigma),
                ignored -> createNoise(seed, sigma)));
        int x = centerX - targetPixels.width() / 2;
        int y = centerY - targetPixels.height() / 2;
        return new Fixture(image(pixels), x + targetPixels.width() / 2.0,
                y + targetPixels.height() / 2.0);
    }

    private static Evaluation evaluate(List<FixtureSpec> specs) {
        AtomicInteger accepted = new AtomicInteger();
        ConcurrentLinkedQueue<String> rejected = new ConcurrentLinkedQueue<>();
        ConcurrentLinkedQueue<String> badCenters = new ConcurrentLinkedQueue<>();
        long started = System.nanoTime();
        ForkJoinPool pool = new ForkJoinPool(Math.min(6, Runtime.getRuntime().availableProcessors()));
        try {
            pool.submit(() -> specs.parallelStream().forEach(spec -> {
                int[] position = POSITIONS[spec.position()];
                Fixture fixture = fixture(position[0], position[1], spec.scale(), spec.brightness(),
                        spec.contrast(), spec.sigma(), SEEDS[spec.position()]);
                Optional<ImageMatch> result = matcher.match(fixture.source(), target, 0.8);
                if (result.isEmpty()) {
                    rejected.add(spec.toString());
                    return;
                }
                accepted.incrementAndGet();
                ImageMatch match = result.orElseThrow();
                double error = Math.hypot(match.centerX() - fixture.centerX(),
                        match.centerY() - fixture.centerY());
                if (error > 3.0) {
                    badCenters.add(spec + " error=" + error + " match=" + match);
                }
            })).join();
        } finally {
            pool.shutdown();
        }
        return new Evaluation(accepted.get(), List.copyOf(rejected), List.copyOf(badCenters),
                (System.nanoTime() - started) / 1_000_000);
    }

    private static byte[] createBackgroundBytes(long seed) {
        byte[] pixels = new byte[WIDTH * HEIGHT * 3];
        Random random = new Random(seed);
        int offset = 0;
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                int value = clamp(205 + (x * 17 + y * 11) % 35 + random.nextInt(9) - 4);
                pixels[offset++] = (byte) clamp(value - 3);
                pixels[offset++] = (byte) clamp(value + 3);
                pixels[offset++] = (byte) value;
            }
        }
        return pixels;
    }

    private static byte[] createNoise(long seed, double sigma) {
        byte[] values = new byte[WIDTH * HEIGHT];
        if (sigma == 0.0) {
            return values;
        }
        Random random = new Random(seed ^ NOISE_SEED_MASK);
        for (int i = 0; i < values.length; i++) {
            values[i] = (byte) Math.max(Byte.MIN_VALUE,
                    Math.min(Byte.MAX_VALUE, Math.round(random.nextGaussian() * sigma)));
        }
        return values;
    }

    private static TargetPixels createTargetPixels(TargetKey key) {
        int width = (int) Math.round(target.getWidth() * key.scale());
        int height = (int) Math.round(target.getHeight() * key.scale());
        BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR);
        Graphics2D graphics = scaled.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(target, 0, 0, width, height, null);
        graphics.dispose();
        byte[] pixels = ((DataBufferByte) scaled.getRaster().getDataBuffer()).getData().clone();
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = (byte) adjust(Byte.toUnsignedInt(pixels[i]), key.brightness(), key.contrast());
        }
        return new TargetPixels(width, height, pixels);
    }

    private static void overlay(byte[] source, TargetPixels overlay, int centerX, int centerY) {
        int x = centerX - overlay.width() / 2;
        int y = centerY - overlay.height() / 2;
        int rowBytes = overlay.width() * 3;
        for (int row = 0; row < overlay.height(); row++) {
            System.arraycopy(overlay.pixels(), row * rowBytes, source,
                    ((y + row) * WIDTH + x) * 3, rowBytes);
        }
    }

    private static void applyNoise(byte[] pixels, byte[] noiseValues) {
        for (int pixel = 0, offset = 0; pixel < noiseValues.length; pixel++) {
            int value = noiseValues[pixel];
            pixels[offset] = (byte) clamp(Byte.toUnsignedInt(pixels[offset++]) + value);
            pixels[offset] = (byte) clamp(Byte.toUnsignedInt(pixels[offset++]) + value);
            pixels[offset] = (byte) clamp(Byte.toUnsignedInt(pixels[offset++]) + value);
        }
    }

    private static BufferedImage image(byte[] pixels) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_3BYTE_BGR);
        byte[] destination = ((DataBufferByte) image.getRaster().getDataBuffer()).getData();
        System.arraycopy(pixels, 0, destination, 0, pixels.length);
        return image;
    }

    private static int adjust(int value, double brightness, double contrast) {
        return clamp((int) Math.round(((value - 127.5) * contrast + 127.5) * brightness));
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }

    record Fixture(BufferedImage source, double centerX, double centerY) {
    }

    private record FixtureSpec(int position, double scale, double brightness,
                               double contrast, double sigma) {
    }

    private record TargetKey(double scale, double brightness, double contrast) {
    }

    private record NoiseKey(long seed, double sigma) {
    }

    private record TargetPixels(int width, int height, byte[] pixels) {
    }

    private record Evaluation(int accepted, List<String> rejected, List<String> badCenters,
                              long elapsedMs) {
        String diagnostics() {
            return "accepted=" + accepted + ", rejected=" + summarize(rejected)
                    + ", badCenters=" + summarize(badCenters) + ", elapsedMs=" + elapsedMs;
        }

        private static List<String> summarize(List<String> values) {
            return values.subList(0, Math.min(30, values.size()));
        }
    }
}
