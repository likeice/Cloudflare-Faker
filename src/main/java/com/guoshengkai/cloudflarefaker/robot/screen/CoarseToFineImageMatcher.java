package com.guoshengkai.cloudflarefaker.robot.screen;

import com.guoshengkai.cloudflarefaker.robot.CloudflareRobotProperties;
import org.bytedeco.javacpp.DoublePointer;
import org.bytedeco.javacv.Java2DFrameUtils;
import org.bytedeco.opencv.opencv_core.Mat;
import org.bytedeco.opencv.opencv_core.Point;
import org.bytedeco.opencv.opencv_core.Rect;
import org.bytedeco.opencv.opencv_core.Scalar;
import org.bytedeco.opencv.opencv_core.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Objects;

import static org.bytedeco.opencv.global.opencv_core.CV_8U;
import static org.bytedeco.opencv.global.opencv_core.minMaxLoc;
import static org.bytedeco.opencv.global.opencv_imgproc.COLOR_BGR2GRAY;
import static org.bytedeco.opencv.global.opencv_imgproc.INTER_AREA;
import static org.bytedeco.opencv.global.opencv_imgproc.INTER_LINEAR;
import static org.bytedeco.opencv.global.opencv_imgproc.TM_CCOEFF_NORMED;
import static org.bytedeco.opencv.global.opencv_imgproc.cvtColor;
import static org.bytedeco.opencv.global.opencv_imgproc.matchTemplate;
import static org.bytedeco.opencv.global.opencv_imgproc.resize;

public final class CoarseToFineImageMatcher {

    private static final Logger log = LoggerFactory.getLogger(CoarseToFineImageMatcher.class);
    private static final double NMS_IOU = 0.30;

    private final double minScale;
    private final double maxScale;
    private final double scaleStep;
    private final double runnerUpMargin;
    private final double coarseReduction;
    private final int coarseCandidates;
    private final int refinementRadius;
    private final int scaleCount;
    private final GrayConverter grayConverter;

    public CoarseToFineImageMatcher(CloudflareRobotProperties properties) {
        this(properties, CoarseToFineImageMatcher::toGray);
    }

    CoarseToFineImageMatcher(CloudflareRobotProperties properties, GrayConverter grayConverter) {
        minScale = properties.getMatcherMinScale();
        maxScale = properties.getMatcherMaxScale();
        scaleStep = properties.getMatcherScaleStep();
        runnerUpMargin = properties.getMatcherRunnerUpMargin();
        coarseReduction = properties.getMatcherCoarseReduction();
        coarseCandidates = properties.getMatcherCoarseCandidates();
        refinementRadius = properties.getMatcherRefinementRadius();
        this.grayConverter = Objects.requireNonNull(grayConverter, "grayConverter");
        if (!Double.isFinite(minScale) || minScale <= 0
                || !Double.isFinite(maxScale) || maxScale < minScale
                || !Double.isFinite(scaleStep) || scaleStep <= 0
                || !Double.isFinite(runnerUpMargin) || runnerUpMargin < 0
                || !Double.isFinite(coarseReduction) || coarseReduction <= 0 || coarseReduction > 1
                || coarseCandidates < 2 || refinementRadius < 0) {
            throw new IllegalArgumentException("Invalid matcher configuration");
        }
        scaleCount = (int) Math.floor((maxScale - minScale) / scaleStep + 1e-9) + 1;
    }

    public Optional<ImageMatch> match(BufferedImage source, BufferedImage target, double threshold) {
        if (source == null || target == null) {
            throw new IllegalArgumentException("Source and target are required");
        }
        if (!Double.isFinite(threshold) || threshold < 0 || threshold > 1) {
            throw new IllegalArgumentException("Threshold must be finite and between 0 and 1");
        }
        long started = System.nanoTime();
        Mat sourceGray = grayConverter.convert(source);
        try {
            Mat targetGray = grayConverter.convert(target);
            try {
                Mat coarseSource = new Mat();
                try {
                    resizeTo(sourceGray, coarseSource,
                            Math.max(1, (int) Math.round(sourceGray.cols() * coarseReduction)),
                            Math.max(1, (int) Math.round(sourceGray.rows() * coarseReduction)), INTER_AREA);
                    List<Candidate> coarse = coarseCandidates(coarseSource, targetGray);
                    if (coarse.isEmpty()) {
                        log.info("No target match: no coarse peaks above suppression floor "
                                        + "(target={}x{}, source={}x{})",
                                targetGray.cols(), targetGray.rows(),
                                sourceGray.cols(), sourceGray.rows());
                        return Optional.empty();
                    }
                    List<Candidate> refined = refine(sourceGray, targetGray, coarse);
                    if (refined.isEmpty()) {
                        log.info("No target match: all coarse seeds rejected during refinement "
                                        + "(target={}x{})", targetGray.cols(), targetGray.rows());
                        return Optional.empty();
                    }
                    refined.sort(Comparator.comparingDouble(Candidate::score).reversed());
                    Candidate best = refined.getFirst();
                    double runnerUp = refined.stream().skip(1)
                            .filter(candidate -> iou(best, candidate) <= NMS_IOU)
                            .mapToDouble(Candidate::score)
                            .max()
                            .orElse(-1.0);
                    if (best.score() < threshold) {
                        log.info("No target match: best score {} below threshold {} "
                                        + "(scale={}, at={},{}, runnerUp={})",
                                best.score(), threshold, best.scale(),
                                best.x(), best.y(), runnerUp);
                        return Optional.empty();
                    }
                    if (best.score() - runnerUp < runnerUpMargin) {
                        log.info("No target match: best score {} barely beats runnerUp {} "
                                        + "(margin {} below required {}, scale={}, at={},{})",
                                best.score(), runnerUp, best.score() - runnerUp,
                                runnerUpMargin, best.scale(), best.x(), best.y());
                        return Optional.empty();
                    }
                    long elapsedMs = (System.nanoTime() - started) / 1_000_000;
                    log.debug("Target matched score={} (runnerUp={}, scale={}, at={},{}) in {} ms",
                            best.score(), runnerUp, best.scale(), best.x(), best.y(), elapsedMs);
                    return Optional.of(new ImageMatch(best.x(), best.y(),
                            best.x() + best.width() / 2.0, best.y() + best.height() / 2.0,
                            best.width(), best.height(), best.scale(), best.score(), runnerUp, elapsedMs));
                } finally {
                    coarseSource.release();
                }
            } finally {
                targetGray.release();
            }
        } finally {
            sourceGray.release();
        }
    }

    private List<Candidate> coarseCandidates(Mat source, Mat target) {
        List<Candidate> candidates = new ArrayList<>();
        int peaksPerScale = Math.max(2, coarseCandidates / 4);
        for (int scaleIndex = 0; scaleIndex < scaleCount; scaleIndex++) {
            double scale = scaleAt(scaleIndex);
            int fullWidth = Math.max(1, (int) Math.round(target.cols() * scale));
            int fullHeight = Math.max(1, (int) Math.round(target.rows() * scale));
            int width = Math.max(1, (int) Math.round(fullWidth * coarseReduction));
            int height = Math.max(1, (int) Math.round(fullHeight * coarseReduction));
            if (width > source.cols() || height > source.rows()) {
                continue;
            }
            Mat scaledTarget = new Mat();
            Mat scores = new Mat();
            try {
                resizeTo(target, scaledTarget, width, height, INTER_AREA);
                matchTemplate(source, scaledTarget, scores, TM_CCOEFF_NORMED);
                for (int peak = 0; peak < peaksPerScale; peak++) {
                    Peak best = maximum(scores);
                    if (best.score() < 0.30) {
                        break;
                    }
                    candidates.add(new Candidate(
                            (int) Math.round(best.x() / coarseReduction),
                            (int) Math.round(best.y() / coarseReduction),
                            fullWidth, fullHeight, scaleIndex, scale, best.score()));
                    int left = Math.max(0, best.x() - width / 2);
                    int top = Math.max(0, best.y() - height / 2);
                    int right = Math.min(scores.cols(), best.x() + width / 2 + 1);
                    int bottom = Math.min(scores.rows(), best.y() + height / 2 + 1);
                    try (Rect suppressionArea = new Rect(left, top, right - left, bottom - top);
                         Mat suppressed = scores.apply(suppressionArea);
                         Scalar suppressedValue = new Scalar(-1.0)) {
                        suppressed.put(suppressedValue);
                    }
                }
            } finally {
                scores.release();
                scaledTarget.release();
            }
        }
        candidates.sort(Comparator.comparingDouble(Candidate::score).reversed());
        return new ArrayList<>(candidates.subList(0, Math.min(coarseCandidates, candidates.size())));
    }

    private List<Candidate> refine(Mat source, Mat target, List<Candidate> coarse) {
        Map<String, Candidate> unique = new HashMap<>();
        for (Candidate seed : coarse) {
            for (int scaleOffset = -1; scaleOffset <= 1; scaleOffset++) {
                int scaleIndex = seed.scaleIndex() + scaleOffset;
                if (scaleIndex < 0 || scaleIndex >= scaleCount) {
                    continue;
                }
                double scale = scaleAt(scaleIndex);
                int width = Math.max(1, (int) Math.round(target.cols() * scale));
                int height = Math.max(1, (int) Math.round(target.rows() * scale));
                int roiX = Math.max(0, seed.x() - refinementRadius);
                int roiY = Math.max(0, seed.y() - refinementRadius);
                int roiRight = Math.min(source.cols(), seed.x() + width + refinementRadius);
                int roiBottom = Math.min(source.rows(), seed.y() + height + refinementRadius);
                if (roiRight - roiX < width || roiBottom - roiY < height) {
                    continue;
                }
                Mat scaledTarget = new Mat();
                Mat scores = new Mat();
                try (Rect roiArea = new Rect(roiX, roiY, roiRight - roiX, roiBottom - roiY);
                     Mat roi = source.apply(roiArea)) {
                    resizeTo(target, scaledTarget, width, height, INTER_LINEAR);
                    matchTemplate(roi, scaledTarget, scores, TM_CCOEFF_NORMED);
                    Peak peak = maximum(scores);
                    Candidate candidate = new Candidate(roiX + peak.x(), roiY + peak.y(),
                            width, height, scaleIndex, scale, peak.score());
                    String key = candidate.x() + ":" + candidate.y() + ":" + width + ":" + height;
                    unique.merge(key, candidate,
                            (left, right) -> left.score() >= right.score() ? left : right);
                } finally {
                    scores.release();
                    scaledTarget.release();
                }
            }
        }
        return new ArrayList<>(unique.values());
    }

    private static Peak maximum(Mat scores) {
        try (DoublePointer min = new DoublePointer(1);
             DoublePointer max = new DoublePointer(1);
             Point minLocation = new Point();
             Point maxLocation = new Point()) {
            minMaxLoc(scores, min, max, minLocation, maxLocation, null);
            return new Peak(maxLocation.x(), maxLocation.y(), max.get());
        }
    }

    private static void resizeTo(Mat source, Mat destination, int width, int height,
                                 int interpolation) {
        try (Size size = new Size(width, height)) {
            resize(source, destination, size, 0, 0, interpolation);
        }
    }

    private static Mat toGray(BufferedImage image) {
        BufferedImage bgr = new BufferedImage(image.getWidth(), image.getHeight(),
                BufferedImage.TYPE_3BYTE_BGR);
        Graphics2D graphics = bgr.createGraphics();
        graphics.drawImage(image, 0, 0, null);
        graphics.dispose();
        Mat color = Java2DFrameUtils.toMat(bgr);
        Mat eightBit = color;
        Mat gray = new Mat();
        try {
            if (color.depth() != CV_8U) {
                eightBit = new Mat();
                color.convertTo(eightBit, CV_8U);
            }
            cvtColor(eightBit, gray, COLOR_BGR2GRAY);
            return gray;
        } catch (RuntimeException exception) {
            gray.release();
            throw exception;
        } finally {
            if (eightBit != color) {
                eightBit.release();
            }
            color.release();
        }
    }

    private static double iou(Candidate left, Candidate right) {
        int intersectionWidth = Math.max(0,
                Math.min(left.x() + left.width(), right.x() + right.width()) - Math.max(left.x(), right.x()));
        int intersectionHeight = Math.max(0,
                Math.min(left.y() + left.height(), right.y() + right.height()) - Math.max(left.y(), right.y()));
        double intersection = (double) intersectionWidth * intersectionHeight;
        double union = (double) left.width() * left.height() + (double) right.width() * right.height()
                - intersection;
        return union == 0 ? 0 : intersection / union;
    }

    private double scaleAt(int index) {
        return minScale + index * scaleStep;
    }

    private record Peak(int x, int y, double score) {
    }

    private record Candidate(int x, int y, int width, int height, int scaleIndex,
                             double scale, double score) {
    }

    /**
     * Returns a newly owned grayscale Mat. Once returned, the matcher releases it exactly once,
     * including when a later conversion or matching stage fails. A converter retains ownership
     * when it throws before returning a Mat.
     */
    @FunctionalInterface
    interface GrayConverter {
        Mat convert(BufferedImage image);
    }
}
