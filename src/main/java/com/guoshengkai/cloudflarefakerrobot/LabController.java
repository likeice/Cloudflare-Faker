package com.guoshengkai.cloudflarefakerrobot;

import com.guoshengkai.cloudflarefaker.robot.TargetImageAsset;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
public class LabController {

    private final TargetImageAsset targetImage;

    public LabController(TargetImageAsset targetImage) {
        this.targetImage = targetImage;
    }

    @GetMapping("/lab")
    public ResponseEntity<Void> lab() {
        return ResponseEntity.status(302).location(URI.create("/lab.html")).build();
    }

    @GetMapping("/lab/target-image")
    public ResponseEntity<byte[]> targetImage() {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(targetImage.mediaType()))
                .body(targetImage.originalBytes());
    }
}
