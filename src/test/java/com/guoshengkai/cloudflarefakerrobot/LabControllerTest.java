package com.guoshengkai.cloudflarefakerrobot;

import com.guoshengkai.cloudflarefaker.robot.TargetImageAsset;
import com.guoshengkai.cloudflarefaker.robot.TargetImageLoader;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.reactive.server.WebTestClient;

class LabControllerTest {

    @Test
    void labRedirectsToStaticExperimentPage() {
        WebTestClient client = client();

        client.get().uri("/lab").exchange()
                .expectStatus().is3xxRedirection()
                .expectHeader().valueEquals("Location", "/lab.html");
    }

    @Test
    void targetImageReturnsConfiguredExternalBytes() {
        TargetImageAsset asset = asset();
        WebTestClient client = WebTestClient.bindToController(new LabController(asset)).build();

        client.get().uri("/lab/target-image").exchange()
                .expectStatus().isOk()
                .expectHeader().contentType("image/png")
                .expectBody(byte[].class).isEqualTo(asset.originalBytes());
    }

    private static WebTestClient client() {
        return WebTestClient.bindToController(new LabController(asset())).build();
    }

    private static TargetImageAsset asset() {
        return new TargetImageLoader(java.nio.file.Path.of("."))
                .load("./robot-assets/lab-target.png");
    }
}
