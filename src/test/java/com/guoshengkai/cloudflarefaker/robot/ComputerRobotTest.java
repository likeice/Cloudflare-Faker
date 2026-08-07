package com.guoshengkai.cloudflarefaker.robot;

import org.junit.jupiter.api.Test;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class ComputerRobotTest {

    @Test
    void retreatPointStaysOnDesktopAndMovesAwayFromClick() {
        Rectangle desktop = new Rectangle(-1280, -200, 3200, 1280);
        Point click = new Point(420, 360);

        Point retreat = ComputerRobot.randomRetreatPoint(click, desktop, 80, 220, new Random(42));

        assertThat(desktop.contains(retreat)).isTrue();
        assertThat(click.distance(retreat)).isBetween(80.0, 221.0);
    }

    @Test
    void retreatPointHandlesClickNearDesktopEdge() {
        Rectangle desktop = new Rectangle(0, 0, 300, 200);
        Point click = new Point(1, 1);

        Point retreat = ComputerRobot.randomRetreatPoint(click, desktop, 60, 120, new Random(7));

        assertThat(desktop.contains(retreat)).isTrue();
        assertThat(click.distance(retreat)).isGreaterThanOrEqualTo(60.0);
    }
}
