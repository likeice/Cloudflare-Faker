package com.guoshengkai.cloudflarefaker.robot;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Iterator;

public final class TargetImageLoader {

    private static final String PNG_MEDIA_TYPE = "image/png";

    private final Path workingDirectory;

    public TargetImageLoader(Path workingDirectory) {
        this.workingDirectory = workingDirectory.toAbsolutePath().normalize();
    }

    public TargetImageAsset load(String configuredPath) {
        Path resolvedPath = resolve(configuredPath);

        try {
            validate(resolvedPath);
            byte[] bytes = Files.readAllBytes(resolvedPath);
            BufferedImage image = decodePng(bytes);
            return new TargetImageAsset(image, bytes, PNG_MEDIA_TYPE, resolvedPath);
        } catch (NoSuchFileException exception) {
            throw new IllegalStateException(
                    "Target image does not exist at " + resolvedPath,
                    exception
            );
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to read or decode target image at " + resolvedPath
                            + ": " + exception.getMessage(),
                    exception
            );
        }
    }

    private Path resolve(String configuredPath) {
        Path path = Path.of(configuredPath);
        if (!path.isAbsolute()) {
            path = workingDirectory.resolve(path);
        }
        return path.toAbsolutePath().normalize();
    }

    private static void validate(Path path) throws IOException {
        BasicFileAttributes attributes = Files.readAttributes(path, BasicFileAttributes.class);
        if (!attributes.isRegularFile()) {
            throw new IllegalStateException("Target image is not a regular file at " + path);
        }
        if (!Files.isReadable(path)) {
            throw new IllegalStateException("Target image is not readable at " + path);
        }
    }

    private static BufferedImage decodePng(byte[] bytes) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (input == null) {
                throw new IOException("Unable to create an image input stream");
            }

            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IOException("Unable to decode target image: unsupported image content");
            }

            ImageReader reader = readers.next();
            try {
                if (!"PNG".equalsIgnoreCase(reader.getFormatName())) {
                    throw new IOException(
                            "Target image content must be PNG, but was " + reader.getFormatName()
                    );
                }
            } finally {
                reader.dispose();
            }
        }

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
        if (image == null) {
            throw new IOException("Unable to decode PNG target image");
        }
        return image;
    }
}
