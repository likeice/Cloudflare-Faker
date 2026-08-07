package com.guoshengkai.cloudflarefaker.robot.mouse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MousePathExecutorTest {

    @AfterEach
    void clearInterrupt() {
        Thread.interrupted();
    }

    @Test
    void executesMovesWithElapsedTimestampDeltas() {
        List<Point> moves = new ArrayList<>();
        List<Long> sleeps = new ArrayList<>();
        MousePathExecutor executor = new MousePathExecutor(
                (x, y) -> moves.add(new Point(x, y)), sleeps::add);

        executor.execute(List.of(
                new MousePathPoint(10, 20, 0),
                new MousePathPoint(15, 25, 12),
                new MousePathPoint(30, 40, 31)));

        assertThat(moves).containsExactly(new Point(10, 20), new Point(15, 25), new Point(30, 40));
        assertThat(sleeps).containsExactly(12L, 19L);
    }

    @Test
    void interruptionStopsLaterPointsAndRestoresInterruptFlag() {
        List<Point> moves = new ArrayList<>();
        MousePathExecutor executor = new MousePathExecutor(
                (x, y) -> moves.add(new Point(x, y)), millis -> {
                    throw new InterruptedException("stop");
                });

        executor.execute(List.of(
                new MousePathPoint(10, 20, 0),
                new MousePathPoint(15, 25, 12),
                new MousePathPoint(30, 40, 31)));

        assertThat(moves).containsExactly(new Point(10, 20));
        assertThat(Thread.currentThread().isInterrupted()).isTrue();
    }
}
