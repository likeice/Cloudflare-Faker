package com.guoshengkai.cloudflarefaker.robot;

import java.awt.image.BufferedImage;
import java.nio.file.Path;

public final class TargetImageAsset {

    private final BufferedImage image;
    private final byte[] originalBytes;
    private final String mediaType;
    private final Path resolvedPath;

    TargetImageAsset(BufferedImage image, byte[] originalBytes, String mediaType, Path resolvedPath) {
        this.image = copy(image);
        this.originalBytes = originalBytes.clone();
        this.mediaType = mediaType;
        this.resolvedPath = resolvedPath;
    }

    public BufferedImage image() {
        return copy(image);
    }

    public byte[] originalBytes() {
        return originalBytes.clone();
    }

    public String mediaType() {
        return mediaType;
    }

    public Path resolvedPath() {
        return resolvedPath;
    }

    private static BufferedImage copy(BufferedImage source) {
        return new BufferedImage(
                source.getColorModel(),
                source.copyData(null),
                source.isAlphaPremultiplied(),
                null
        );
    }
}
