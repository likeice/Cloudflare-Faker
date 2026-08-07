package com.guoshengkai.cloudflarefaker.robot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFileAttributeView;
import java.lang.reflect.Modifier;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class TargetImageLoaderTest {

    @TempDir
    Path tempDir;

    @Test
    void relativePathResolvesAgainstInjectedWorkingDirectory() throws IOException {
        Path imagePath = tempDir.resolve("assets/target.png");
        byte[] png = pngBytes(0xff123456);
        Files.createDirectories(imagePath.getParent());
        Files.write(imagePath, png);

        TargetImageAsset asset = new TargetImageLoader(tempDir).load("assets/target.png");

        assertThat(asset.resolvedPath()).isEqualTo(imagePath.toAbsolutePath().normalize());
        assertThat(asset.mediaType()).isEqualTo("image/png");
        assertThat(asset.originalBytes()).containsExactly(png);
        assertThat(asset.image().getRGB(0, 0)).isEqualTo(0xff123456);
    }

    @Test
    void absolutePathIsNotRebased() throws IOException {
        Path otherWorkingDirectory = tempDir.resolve("working");
        Path imagePath = tempDir.resolve("absolute.png").toAbsolutePath();
        Files.createDirectories(otherWorkingDirectory);
        Files.write(imagePath, pngBytes(0xffabcdef));

        TargetImageAsset asset = new TargetImageLoader(otherWorkingDirectory).load(imagePath.toString());

        assertThat(asset.resolvedPath()).isEqualTo(imagePath.normalize());
    }

    @Test
    void assetDefensivelyCopiesConstructorInputs() throws IOException {
        Path imagePath = tempDir.resolve("target.png").toAbsolutePath().normalize();
        byte[] sourceBytes = pngBytes(0xff2468ac);
        byte[] expectedBytes = sourceBytes.clone();
        BufferedImage sourceImage = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
        sourceImage.setRGB(0, 0, 0xff2468ac);

        TargetImageAsset asset = new TargetImageAsset(
                sourceImage, sourceBytes, "image/png", imagePath
        );
        sourceBytes[0] = 0;
        sourceImage.setRGB(0, 0, 0);

        assertThat(asset.originalBytes()).containsExactly(expectedBytes);
        assertThat(asset.image().getRGB(0, 0)).isEqualTo(0xff2468ac);
    }

    @Test
    void assetAccessorsReturnDefensiveCopies() throws IOException {
        byte[] sourceBytes = pngBytes(0xff2468ac);
        BufferedImage sourceImage = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
        sourceImage.setRGB(0, 0, 0xff2468ac);
        TargetImageAsset asset = new TargetImageAsset(
                sourceImage, sourceBytes, "image/png", tempDir.resolve("target.png")
        );

        byte[] returnedBytes = asset.originalBytes();
        BufferedImage returnedImage = asset.image();
        returnedBytes[0] = 0;
        returnedImage.setRGB(0, 0, 0);

        assertThat(asset.originalBytes()).containsExactly(sourceBytes);
        assertThat(asset.image().getRGB(0, 0)).isEqualTo(0xff2468ac);
    }

    @Test
    void missingFileIncludesResolvedPathAndCause() {
        Path expectedPath = tempDir.resolve("missing.png").toAbsolutePath().normalize();

        assertThatThrownBy(() -> new TargetImageLoader(tempDir).load("missing.png"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(expectedPath.toString())
                .hasMessageContaining("does not exist")
                .hasCauseInstanceOf(IOException.class);
    }

    @Test
    void directoryIncludesResolvedPathAndReason() throws IOException {
        Path directory = Files.createDirectory(tempDir.resolve("target.png"));

        assertThatThrownBy(() -> new TargetImageLoader(tempDir).load("target.png"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(directory.toAbsolutePath().normalize().toString())
                .hasMessageContaining("regular file");
    }

    @Test
    void unreadableFileIncludesResolvedPathAndReason() throws IOException {
        Path imagePath = tempDir.resolve("unreadable.png");
        Files.write(imagePath, pngBytes(0xff112233));
        assumeTrue(Files.getFileAttributeView(imagePath, PosixFileAttributeView.class) != null);
        Set<PosixFilePermission> originalPermissions = Files.getPosixFilePermissions(imagePath);
        try {
            Files.setPosixFilePermissions(imagePath, Set.of());
            assumeFalse(Files.isReadable(imagePath));

            assertThatThrownBy(() -> new TargetImageLoader(tempDir).load("unreadable.png"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining(imagePath.toAbsolutePath().normalize().toString())
                    .hasMessageContaining("readable");
        } finally {
            Files.setPosixFilePermissions(imagePath, originalPermissions);
        }
    }

    @Test
    void undecodableFileIncludesResolvedPathAndReason() throws IOException {
        Path imagePath = tempDir.resolve("invalid.png");
        Files.writeString(imagePath, "not an image");

        assertThatThrownBy(() -> new TargetImageLoader(tempDir).load("invalid.png"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(imagePath.toAbsolutePath().normalize().toString())
                .hasMessageContaining("decode")
                .hasCauseInstanceOf(IOException.class);
    }

    @Test
    void jpegContentIsRejectedEvenWithPngExtension() throws IOException {
        Path imagePath = tempDir.resolve("actually-jpeg.png");
        Files.write(imagePath, jpegBytes(0xff336699));

        assertThatThrownBy(() -> new TargetImageLoader(tempDir).load("actually-jpeg.png"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(imagePath.toAbsolutePath().normalize().toString())
                .hasMessageContaining("PNG")
                .hasCauseInstanceOf(IOException.class);
    }

    @Test
    void preservesPackageVisibleRobotAndBufferedImageConstructor() throws NoSuchMethodException {
        var constructor = ComputerCloudflareRobotDriver.class.getDeclaredConstructor(
                ComputerRobot.class, BufferedImage.class
        );

        assertThat(Modifier.isPublic(constructor.getModifiers())).isFalse();
        assertThat(Modifier.isPrivate(constructor.getModifiers())).isFalse();
        assertThat(Modifier.isProtected(constructor.getModifiers())).isFalse();
    }

    @Test
    void propertiesDefaultToLabTargetPath() {
        assertThat(new CloudflareRobotProperties().getTargetImage())
                .isEqualTo("./robot-assets/lab-target.png");
    }

    private static byte[] pngBytes(int rgb) throws IOException {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, rgb);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private static byte[] jpegBytes(int rgb) throws IOException {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, rgb);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "jpeg", output);
        return output.toByteArray();
    }
}
