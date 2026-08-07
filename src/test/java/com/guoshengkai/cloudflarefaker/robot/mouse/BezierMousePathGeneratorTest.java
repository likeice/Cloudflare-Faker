package com.guoshengkai.cloudflarefaker.robot.mouse;

import org.junit.jupiter.api.Test;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class BezierMousePathGeneratorTest {

    private static final Rectangle DESKTOP = new Rectangle(0, 0, 1920, 1080);

    @Test
    void smoothstepHasExpectedEndpointsShapeAndMonotonicity() {
        for (double t : new double[]{0.0, 0.01, 0.1, 0.25, 0.5, 0.73, 0.9, 0.99, 1.0}) {
            assertThat(BezierMousePathGenerator.smoothstep(t))
                    .as("t=%s", t)
                    .isCloseTo(3.0 * t * t - 2.0 * t * t * t, within(1.0e-15));
        }

        double previous = -1.0;
        for (int index = 0; index <= 100; index++) {
            double eased = BezierMousePathGenerator.smoothstep(index / 100.0);
            assertThat(eased).isGreaterThanOrEqualTo(previous);
            previous = eased;
        }
    }

    @Test
    void baseCurveAndControlGeometryRepeatForSameSeed() {
        Point start = new Point(200, 300);
        Point target = new Point(1500, 800);
        BezierMousePathGenerator first = generator(8128L, 0.0, DESKTOP);
        BezierMousePathGenerator second = generator(8128L, 0.0, DESKTOP);

        BezierMousePathGenerator.ControlPoints firstControls = first.controlPoints(start, target);
        BezierMousePathGenerator.ControlPoints secondControls = second.controlPoints(start, target);

        assertThat(firstControls).isEqualTo(secondControls);
        assertThat(first.generateBaseCurve(start, target))
                .isEqualTo(second.generateBaseCurve(start, target));
    }

    @Test
    void baseCurveAndControlGeometryDifferForDistinctSeeds() {
        Point start = new Point(200, 300);
        Point target = new Point(1500, 800);
        BezierMousePathGenerator first = generator(1001L, 0.0, DESKTOP);
        BezierMousePathGenerator second = generator(2002L, 0.0, DESKTOP);

        BezierMousePathGenerator.ControlPoints firstControls = first.controlPoints(start, target);
        BezierMousePathGenerator.ControlPoints secondControls = second.controlPoints(start, target);

        assertThat(firstControls).isNotEqualTo(secondControls);
        assertThat(first.generateBaseCurve(start, target))
                .isNotEqualTo(second.generateBaseCurve(start, target));
    }

    @Test
    void bothControlOffsetsStayWithinDistanceDependentBound() {
        Point start = new Point(250, 250);
        for (Point target : List.of(new Point(300, 270), new Point(900, 500), new Point(1800, 900))) {
            double expectedBound = Math.min(start.distance(target) * 0.12, 80.0);
            for (long seed = 0; seed < 50; seed++) {
                BezierMousePathGenerator.ControlPoints controls =
                        generator(seed, 0.0, DESKTOP).controlPoints(start, target);

                assertThat(Math.abs(signedPerpendicularOffset(controls.first(), start, target)))
                        .isLessThanOrEqualTo(expectedBound + 1.0e-9);
                assertThat(Math.abs(signedPerpendicularOffset(controls.second(), start, target)))
                        .isLessThanOrEqualTo(expectedBound + 1.0e-9);
            }
        }
    }

    @Test
    void controlPointsAreClampedBeforeCurveSamplingNearDesktopEdges() {
        Rectangle bounds = new Rectangle(-40, -30, 120, 90);
        Point start = new Point(-40, -30);
        Point target = new Point(79, 59);

        for (long seed = 0; seed < 100; seed++) {
            BezierMousePathGenerator.ControlPoints controls =
                    generator(seed, 0.0, bounds).controlPoints(start, target);
            assertControlInside(controls.first(), bounds);
            assertControlInside(controls.second(), bounds);
        }
    }

    @Test
    void externalRandomConsumptionAfterOptionsConstructionCannotChangeOutput() {
        Point start = new Point(100, 100);
        Point target = new Point(1200, 700);
        Random external = new Random(90210L);
        BezierMousePathGenerator isolated = generator(external, 20.0, DESKTOP, 480, 12, 8, 90);
        external.nextLong();
        external.nextDouble();
        external.ints(100).toArray();

        List<MousePathPoint> actual = isolated.generate(start, target);
        List<MousePathPoint> expected = generator(
                new Random(90210L), 20.0, DESKTOP, 480, 12, 8, 90).generate(start, target);

        assertThat(actual).isEqualTo(expected);
    }

    @Test
    void observationSeamsAndCallOrderCannotChangeGeneratedPath() {
        Point start = new Point(100, 150);
        Point target = new Point(1400, 750);
        BezierMousePathGenerator observed = generator(77L, 16.0, DESKTOP);
        BezierMousePathGenerator pristine = generator(77L, 16.0, DESKTOP);

        observed.controlPoints(start, target);
        List<MousePathPoint> observedBase = observed.generateBaseCurve(start, target);
        observed.applyPerturbation(observedBase, start, target);

        assertThat(observed.generate(start, target)).isEqualTo(pristine.generate(start, target));
        assertThat(observed.generate(start, target)).isEqualTo(observed.generate(start, target));
    }

    @Test
    void baseCurveUsesEasedTimeAndExactEndpointsWithoutPerturbation() {
        BezierMousePathGenerator generator = generator(7L, 0.0, DESKTOP);
        Point start = new Point(100, 200);
        Point target = new Point(900, 700);

        List<MousePathPoint> base = generator.generateBaseCurve(start, target);

        assertEndpoints(base, start, target);
        assertTiming(base, 480, 12);
        double previousProgress = -1.0;
        double dx = target.x - start.x;
        double dy = target.y - start.y;
        for (int index = 0; index < base.size(); index++) {
            MousePathPoint point = base.get(index);
            double progress = ((point.x() - start.x) * dx + (point.y() - start.y) * dy)
                    / (dx * dx + dy * dy);
            assertThat(progress).isGreaterThanOrEqualTo(previousProgress - 0.01);
            previousProgress = progress;
        }
    }

    @Test
    void perturbationStaysInsideSinusoidalEnvelopeAndLeavesEndpointsUntouched() {
        double cap = 18.0;
        Point start = new Point(150, 150);
        Point target = new Point(1050, 650);
        BezierMousePathGenerator generator = generator(44L, cap, DESKTOP);
        List<MousePathPoint> base = generator.generateBaseCurve(start, target);

        List<MousePathPoint> perturbed = generator.applyPerturbation(base, start, target);

        assertEndpoints(perturbed, start, target);
        double length = start.distance(target);
        for (int index = 0; index < perturbed.size(); index++) {
            double t = index / (double) (perturbed.size() - 1);
            double signedOffset = signedPerpendicularDistance(base.get(index), perturbed.get(index), start, target);
            assertThat(Math.abs(signedOffset))
                    .isLessThanOrEqualTo(cap * Math.sin(Math.PI * t) + Math.sqrt(2.0));
            assertThat(perturbed.get(index).elapsedMs()).isEqualTo(base.get(index).elapsedMs());
        }
        assertThat(length).isPositive();
    }

    @Test
    void completePathHasValidTimingBoundsAndExactEndpoints() {
        Rectangle bounds = new Rectangle(-200, -100, 1200, 800);
        Point start = new Point(-150, -50);
        Point target = new Point(950, 650);

        List<MousePathPoint> path = generator(91L, 14.0, bounds).generate(start, target);

        assertEndpoints(path, start, target);
        assertTiming(path, 480, 12);
        assertThat(path).allSatisfy(point -> {
            assertThat(point.x()).isBetween(bounds.x, bounds.x + bounds.width - 1);
            assertThat(point.y()).isBetween(bounds.y, bounds.y + bounds.height - 1);
        });
    }

    @Test
    void pointCountIsBoundedAndDoesNotDecreaseWithDistance() {
        BezierMousePathGenerator generator = generator(5L, 0.0, DESKTOP);
        int near = generator.generate(new Point(100, 100), new Point(110, 100)).size();
        int medium = generator.generate(new Point(100, 100), new Point(500, 100)).size();
        int far = generator.generate(new Point(100, 100), new Point(1800, 900)).size();

        assertThat(near).isBetween(8, 90);
        assertThat(medium).isGreaterThanOrEqualTo(near);
        assertThat(far).isGreaterThanOrEqualTo(medium).isLessThanOrEqualTo(90);
    }

    @Test
    void shortDurationRejectsUnsatisfiableMinimumPointCount() {
        assertThatThrownBy(() -> new MousePathOptions(
                5, 10, 80, 200, 5.0, DESKTOP, new Random(1L)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("minPointCount");
    }

    @Test
    void satisfiableHighPointCountStaysWithinRangeWithStrictTimestamps() {
        BezierMousePathGenerator generator = generator(
                new Random(1L), 5.0, DESKTOP, 50, 1, 40, 200);

        List<MousePathPoint> path = generator.generate(new Point(10, 10), new Point(1900, 1000));

        assertThat(path.size()).isBetween(40, 200);
        assertTiming(path, 50, 1);
    }

    @Test
    void zeroDistanceOnePixelAndNegativeBoundsHaveExactStrictlyTimedEndpoints() {
        Rectangle bounds = new Rectangle(-500, -400, 1000, 800);
        BezierMousePathGenerator stationaryGenerator = generator(31L, 12.0, bounds);
        Point stationary = new Point(-250, -125);
        List<MousePathPoint> stationaryPath = stationaryGenerator.generate(stationary, stationary);

        assertEndpoints(stationaryPath, stationary, stationary);
        assertTiming(stationaryPath, 480, 12);
        assertThat(stationaryPath).allSatisfy(point -> {
            assertThat(point.x()).isEqualTo(stationary.x);
            assertThat(point.y()).isEqualTo(stationary.y);
        });

        Point adjacent = new Point(-249, -125);
        List<MousePathPoint> onePixelPath = generator(31L, 12.0, bounds).generate(stationary, adjacent);
        assertEndpoints(onePixelPath, stationary, adjacent);
        assertTiming(onePixelPath, 480, 12);
        assertThat(onePixelPath).allSatisfy(point -> {
            assertThat(point.x()).isBetween(bounds.x, bounds.x + bounds.width - 1);
            assertThat(point.y()).isBetween(bounds.y, bounds.y + bounds.height - 1);
        });
    }

    @Test
    void seededGenerationIsRepeatable() {
        Point start = new Point(40, 60);
        Point target = new Point(1600, 900);

        List<MousePathPoint> first = generator(123456L, 20.0, DESKTOP).generate(start, target);
        List<MousePathPoint> second = generator(123456L, 20.0, DESKTOP).generate(start, target);

        assertThat(first).isEqualTo(second);
    }

    @Test
    void perturbationHasBalancedSignsRepresentativeOccupancyAndZeroMeanAcrossSeeds() {
        double cap = 20.0;
        Point start = new Point(300, 300);
        Point target = new Point(1500, 700);
        double sum = 0.0;
        int samples = 0;
        int positive = 0;
        int negative = 0;
        int nonzero = 0;
        int lowEnvelopeFraction = 0;
        int midEnvelopeFraction = 0;
        int highEnvelopeFraction = 0;

        for (long seed = 0; seed < 100; seed++) {
            BezierMousePathGenerator generator = generator(seed, cap, DESKTOP);
            List<MousePathPoint> base = generator.generateBaseCurve(start, target);
            List<MousePathPoint> perturbed = generator.applyPerturbation(base, start, target);
            for (int index = 1; index < base.size() - 1; index++) {
                double offset = signedPerpendicularDistance(base.get(index), perturbed.get(index), start, target);
                sum += offset;
                positive += offset > 0.0 ? 1 : 0;
                negative += offset < 0.0 ? 1 : 0;
                nonzero += offset != 0.0 ? 1 : 0;
                double t = index / (double) (base.size() - 1);
                double envelope = cap * Math.sin(Math.PI * t);
                double fraction = Math.min(1.0, Math.abs(offset) / envelope);
                lowEnvelopeFraction += fraction < 1.0 / 3.0 ? 1 : 0;
                midEnvelopeFraction += fraction >= 1.0 / 3.0 && fraction < 2.0 / 3.0 ? 1 : 0;
                highEnvelopeFraction += fraction >= 2.0 / 3.0 ? 1 : 0;
                samples++;
            }
        }

        assertThat(Math.abs(sum / samples)).isLessThan(cap * 0.10);
        assertThat(Math.abs(positive - negative)).isLessThan(samples / 10);
        assertThat(nonzero).isGreaterThan((int) (samples * 0.70));
        assertThat(lowEnvelopeFraction).isGreaterThan(samples / 8);
        assertThat(midEnvelopeFraction).isGreaterThan(samples / 8);
        assertThat(highEnvelopeFraction).isGreaterThan(samples / 8);
    }

    @Test
    void optionsValidateRangesAndDefensivelyCopyBounds() {
        Rectangle mutableBounds = new Rectangle(0, 0, 100, 100);
        MousePathOptions options = new MousePathOptions(200, 10, 4, 30, 5.0,
                mutableBounds, new Random(1));
        mutableBounds.width = 1;
        Rectangle returned = options.desktopBounds();
        returned.height = 1;

        assertThat(options.desktopBounds()).isEqualTo(new Rectangle(0, 0, 100, 100));
        assertThatThrownBy(() -> new MousePathOptions(0, 10, 4, 30, 5.0, DESKTOP, new Random()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MousePathOptions(200, 0, 4, 30, 5.0, DESKTOP, new Random()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MousePathOptions(200, 10, 1, 30, 5.0, DESKTOP, new Random()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MousePathOptions(200, 10, 10, 9, 5.0, DESKTOP, new Random()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MousePathOptions(200, 10, 4, 30, -0.1, DESKTOP, new Random()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MousePathOptions(200, 10, 4, 30, Double.NaN, DESKTOP, new Random()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MousePathOptions(200, 10, 4, 30, Double.POSITIVE_INFINITY,
                DESKTOP, new Random())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MousePathOptions(200, 10, 4, 30, 5.0,
                new Rectangle(0, 0, 0, 10), new Random())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MousePathOptions(200, 10, 4, 30, 5.0, DESKTOP, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsEndpointsOutsideDesktopBounds() {
        BezierMousePathGenerator generator = generator(1L, 10.0, new Rectangle(0, 0, 100, 100));

        assertThatThrownBy(() -> generator.generate(new Point(-1, 20), new Point(50, 50)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> generator.generate(new Point(20, 20), new Point(100, 50)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static BezierMousePathGenerator generator(long seed, double cap, Rectangle bounds) {
        return generator(new Random(seed), cap, bounds, 480, 12, 8, 90);
    }

    private static BezierMousePathGenerator generator(Random random, double cap, Rectangle bounds,
                                                       long duration, long tick, int min, int max) {
        return new BezierMousePathGenerator(new MousePathOptions(
                duration, tick, min, max, cap, bounds, random));
    }

    private static void assertEndpoints(List<MousePathPoint> path, Point start, Point target) {
        assertThat(path.getFirst()).isEqualTo(new MousePathPoint(start.x, start.y, 0));
        assertThat(path.getLast().x()).isEqualTo(target.x);
        assertThat(path.getLast().y()).isEqualTo(target.y);
    }

    private static void assertTiming(List<MousePathPoint> path, long duration, long tick) {
        long previous = -1;
        for (MousePathPoint point : path) {
            assertThat(point.elapsedMs()).isGreaterThan(previous);
            previous = point.elapsedMs();
        }
        assertThat(Math.abs(path.getLast().elapsedMs() - duration)).isLessThanOrEqualTo(tick);
    }

    private static double signedPerpendicularDistance(MousePathPoint base, MousePathPoint perturbed,
                                                      Point start, Point target) {
        double dx = target.x - start.x;
        double dy = target.y - start.y;
        double length = Math.hypot(dx, dy);
        return ((perturbed.x() - base.x()) * -dy + (perturbed.y() - base.y()) * dx) / length;
    }

    private static double signedPerpendicularOffset(Point2D.Double control, Point start, Point target) {
        double dx = target.x - start.x;
        double dy = target.y - start.y;
        double length = Math.hypot(dx, dy);
        double progress = control == null ? 0.0
                : ((control.x - start.x) * dx + (control.y - start.y) * dy) / (length * length);
        double lineX = start.x + progress * dx;
        double lineY = start.y + progress * dy;
        return ((control.x - lineX) * -dy + (control.y - lineY) * dx) / length;
    }

    private static void assertControlInside(Point2D.Double control, Rectangle bounds) {
        assertThat(control.x).isBetween((double) bounds.x, (double) (bounds.x + bounds.width - 1));
        assertThat(control.y).isBetween((double) bounds.y, (double) (bounds.y + bounds.height - 1));
    }
}
