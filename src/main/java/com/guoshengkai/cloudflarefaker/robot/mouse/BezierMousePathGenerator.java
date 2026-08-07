package com.guoshengkai.cloudflarefaker.robot.mouse;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/** Generates bounded, eased mouse paths without executing mouse input. */
public final class BezierMousePathGenerator {

    private static final double POINT_SPACING_PIXELS = 18.0;
    private static final double CONTROL_OFFSET_RATIO = 0.12;
    private static final double MAX_CONTROL_OFFSET_PIXELS = 80.0;
    private static final long CONTROL_STREAM_SALT = 0x243f6a8885a308d3L;
    private static final long PERTURBATION_STREAM_SALT = 0x13198a2e03707344L;

    private final MousePathOptions options;

    public BezierMousePathGenerator(MousePathOptions options) {
        this.options = Objects.requireNonNull(options, "options");
    }

    public List<MousePathPoint> generate(Point start, Point target) {
        validateEndpoint(start, "start");
        validateEndpoint(target, "target");
        return applyPerturbation(generateBaseCurve(start, target), start, target);
    }

    static double smoothstep(double t) {
        if (!Double.isFinite(t) || t < 0.0 || t > 1.0) {
            throw new IllegalArgumentException("t must be finite and between zero and one");
        }
        return t * t * (3.0 - 2.0 * t);
    }

    List<MousePathPoint> generateBaseCurve(Point start, Point target) {
        validateEndpoint(start, "start");
        validateEndpoint(target, "target");

        int count = pointCount(start.distance(target));
        ControlPoints controls = controlPoints(start, target);
        Rectangle bounds = options.desktopBounds();
        List<MousePathPoint> points = new ArrayList<>(count);

        for (int index = 0; index < count; index++) {
            double normalizedTime = index / (double) (count - 1);
            double t = smoothstep(normalizedTime);
            double inverse = 1.0 - t;
            double x = inverse * inverse * inverse * start.x
                    + 3.0 * inverse * inverse * t * controls.first.x
                    + 3.0 * inverse * t * t * controls.second.x
                    + t * t * t * target.x;
            double y = inverse * inverse * inverse * start.y
                    + 3.0 * inverse * inverse * t * controls.first.y
                    + 3.0 * inverse * t * t * controls.second.y
                    + t * t * t * target.y;
            long elapsed = Math.round(normalizedTime * options.requestedDurationMs());
            points.add(new MousePathPoint(clampX(x, bounds), clampY(y, bounds), elapsed));
        }

        restoreEndpoints(points, start, target);
        return List.copyOf(points);
    }

    ControlPoints controlPoints(Point start, Point target) {
        validateEndpoint(start, "start");
        validateEndpoint(target, "target");
        double dx = target.x - start.x;
        double dy = target.y - start.y;
        double distance = Math.hypot(dx, dy);
        double normalX = distance == 0.0 ? 0.0 : -dy / distance;
        double normalY = distance == 0.0 ? 0.0 : dx / distance;
        double bound = Math.min(distance * CONTROL_OFFSET_RATIO, MAX_CONTROL_OFFSET_PIXELS);
        RandomGenerator random = randomStream(CONTROL_STREAM_SALT);
        double firstOffset = randomControlOffset(random, bound);
        double secondOffset = randomControlOffset(random, bound);
        Rectangle bounds = options.desktopBounds();
        return new ControlPoints(
                new Point2D.Double(clamp(start.x + dx * 0.30 + normalX * firstOffset,
                                bounds.x, (double) bounds.x + bounds.width - 1),
                        clamp(start.y + dy * 0.30 + normalY * firstOffset,
                                bounds.y, (double) bounds.y + bounds.height - 1)),
                new Point2D.Double(clamp(start.x + dx * 0.70 + normalX * secondOffset,
                                bounds.x, (double) bounds.x + bounds.width - 1),
                        clamp(start.y + dy * 0.70 + normalY * secondOffset,
                                bounds.y, (double) bounds.y + bounds.height - 1)));
    }

    List<MousePathPoint> applyPerturbation(List<MousePathPoint> base, Point start, Point target) {
        Objects.requireNonNull(base, "base");
        validateEndpoint(start, "start");
        validateEndpoint(target, "target");
        if (base.size() < 2) {
            throw new IllegalArgumentException("base path must contain at least two points");
        }

        double dx = target.x - start.x;
        double dy = target.y - start.y;
        double distance = Math.hypot(dx, dy);
        double normalX = distance == 0.0 ? 0.0 : -dy / distance;
        double normalY = distance == 0.0 ? 0.0 : dx / distance;
        Rectangle bounds = options.desktopBounds();
        RandomGenerator random = randomStream(PERTURBATION_STREAM_SALT);
        List<MousePathPoint> points = new ArrayList<>(base.size());
        for (int index = 0; index < base.size(); index++) {
            MousePathPoint point = Objects.requireNonNull(base.get(index), "base point");
            double t = index / (double) (base.size() - 1);
            double envelope = options.maxPerturbation() * Math.sin(Math.PI * t);
            double signedOffset = envelope == 0.0 || index == 0 || index == base.size() - 1
                    ? 0.0 : random.nextDouble(-envelope, envelope);
            points.add(new MousePathPoint(
                    clampX(point.x() + normalX * signedOffset, bounds),
                    clampY(point.y() + normalY * signedOffset, bounds),
                    point.elapsedMs()));
        }

        restoreEndpoints(points, start, target);
        return List.copyOf(points);
    }

    private int pointCount(double distance) {
        long distanceCount = (long) Math.ceil(distance / POINT_SPACING_PIXELS) + 2;
        long desired = Math.clamp(distanceCount, options.minPointCount(), options.maxPointCount());
        long intervals = options.requestedDurationMs() / options.schedulerTickMs();
        long schedulable = intervals >= options.maxPointCount()
                ? options.maxPointCount() : intervals + 1L;
        return (int) Math.min(desired, schedulable);
    }

    private static double randomControlOffset(RandomGenerator random, double bound) {
        return bound == 0.0 ? 0.0 : random.nextDouble(-bound, bound);
    }

    private RandomGenerator randomStream(long salt) {
        return new SplittableRandom(mix64(options.seed() ^ salt));
    }

    private static long mix64(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }

    private void validateEndpoint(Point point, String name) {
        Objects.requireNonNull(point, name);
        if (!options.desktopBounds().contains(point)) {
            throw new IllegalArgumentException(name + " must be inside desktopBounds");
        }
    }

    private static int clampX(double x, Rectangle bounds) {
        return (int) Math.clamp(Math.round(x), bounds.x, (long) bounds.x + bounds.width - 1);
    }

    private static int clampY(double y, Rectangle bounds) {
        return (int) Math.clamp(Math.round(y), bounds.y, (long) bounds.y + bounds.height - 1);
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(value, maximum));
    }

    private static void restoreEndpoints(List<MousePathPoint> points, Point start, Point target) {
        points.set(0, new MousePathPoint(start.x, start.y, 0));
        long finalElapsed = points.getLast().elapsedMs();
        points.set(points.size() - 1, new MousePathPoint(target.x, target.y, finalElapsed));
    }

    record ControlPoints(Point2D.Double first, Point2D.Double second) {
    }
}
