package com.guoshengkai.cloudflarefaker.robot.mouse;

import java.util.List;
import java.util.Objects;

public final class MousePathExecutor {

    private final MouseMover mover;
    private final Sleeper sleeper;

    public MousePathExecutor(MouseMover mover, Sleeper sleeper) {
        this.mover = Objects.requireNonNull(mover, "mover");
        this.sleeper = Objects.requireNonNull(sleeper, "sleeper");
    }

    public void execute(List<MousePathPoint> points) {
        Objects.requireNonNull(points, "points");
        long previousElapsed = 0;
        for (MousePathPoint point : points) {
            long delay = point.elapsedMs() - previousElapsed;
            if (delay < 0) {
                throw new IllegalArgumentException("path timestamps must be nondecreasing");
            }
            try {
                if (delay > 0) {
                    sleeper.sleep(delay);
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            }
            mover.move(point.x(), point.y());
            previousElapsed = point.elapsedMs();
        }
    }

    @FunctionalInterface
    public interface MouseMover {
        void move(int x, int y);
    }

    @FunctionalInterface
    public interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }
}
