package com.guoshengkai.cloudflarefaker.robot;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class LabTargetAssetTest {

    private static final Path TARGET_PATH = Path.of("robot-assets", "lab-target.png");
    private static final Path CLASSPATH_TARGET_PATH =
            Path.of("src", "main", "resources", "lab-target.png");

    @Test
    void labTargetHasExpectedDimensionsOpacityAndMarkers() throws IOException {
        assertThat(TARGET_PATH).exists().isRegularFile();
        assertThat(CLASSPATH_TARGET_PATH).doesNotExist();

        BufferedImage image = ImageIO.read(TARGET_PATH.toFile());

        assertThat(image).isNotNull();
        assertThat(image.getWidth()).isEqualTo(48);
        assertThat(image.getHeight()).isEqualTo(48);
        assertThat(image.getColorModel().hasAlpha()).isTrue();

        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                assertThat((image.getRGB(x, y) >>> 24) & 0xff)
                        .as("alpha at (%s,%s)", x, y)
                        .isEqualTo(255);
                if (isIntendedDarkPixel(x, y)) {
                    assertThat(luminance(image, x, y))
                            .as("dark shape at (%s,%s)", x, y)
                            .isLessThan(40);
                } else {
                    assertThat(luminance(image, x, y))
                            .as("white background at (%s,%s)", x, y)
                            .isGreaterThan(245);
                }
            }
        }

        assertThat(luminance(image, 34, 13)).isLessThan(40);
        assertThat(luminance(image, 13, 13)).isGreaterThan(245);
    }

    private static boolean isIntendedDarkPixel(int x, int y) {
        boolean border = ((x == 8 || x == 39) && y >= 8 && y <= 39)
                || ((y == 8 || y == 39) && x >= 8 && x <= 39);
        boolean centralDot = x >= 23 && x <= 25 && y >= 23 && y <= 25;
        boolean upperRightMarker = x >= 33 && x <= 35 && y >= 12 && y <= 14;
        return border || centralDot || upperRightMarker;
    }

    private static double luminance(BufferedImage image, int x, int y) {
        int rgb = image.getRGB(x, y);
        int red = (rgb >>> 16) & 0xff;
        int green = (rgb >>> 8) & 0xff;
        int blue = rgb & 0xff;
        return 0.2126 * red + 0.7152 * green + 0.0722 * blue;
    }
}
