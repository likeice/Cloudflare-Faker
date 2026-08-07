package com.guoshengkai.cloudflarefakerrobot;

import com.guoshengkai.cloudflarefaker.robot.CloudflareRobotManager;
import com.guoshengkai.cloudflarefaker.robot.RobotClickResult;
import com.guoshengkai.cloudflarefaker.robot.RobotDetection;
import com.guoshengkai.cloudflarefaker.robot.RobotMovement;
import com.guoshengkai.cloudflarefaker.robot.RobotStatus;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.mockito.Mockito.when;

@WebFluxTest(RobotController.class)
class RobotControllerTest {

    @Resource
    private WebTestClient webTestClient;

    @MockitoBean
    private CloudflareRobotManager robotManager;

    @Test
    void startStopAndStatusExposeLegacyMappings() {
        when(robotManager.start()).thenReturn(new RobotStatus(true, 2, null, null));
        when(robotManager.stop()).thenReturn(new RobotStatus(false, 2, null, null));
        when(robotManager.status()).thenReturn(new RobotStatus(false, 2, null, "last failure"));

        webTestClient.post().uri("/robot/start").exchange()
                .expectStatus().isOk().expectBody()
                .jsonPath("$.running").isEqualTo(true)
                .jsonPath("$.clickCount").isEqualTo(2);
        webTestClient.post().uri("/robot/stop").exchange()
                .expectStatus().isOk().expectBody()
                .jsonPath("$.running").isEqualTo(false);
        webTestClient.get().uri("/robot/status").exchange()
                .expectStatus().isOk().expectBody()
                .jsonPath("$.running").isEqualTo(false)
                .jsonPath("$.lastError").isEqualTo("last failure");
    }

    @Test
    void bodylessClickOnceReturnsMatchedLegacyFieldsAndMetadata() {
        when(robotManager.clickOnce()).thenReturn(RobotClickResult.clicked(
                "attempt-1", RobotDetection.matched(11, 22, 30, 18, 0.94, 16),
                new RobotMovement(11, 22, 230, 15)));

        webTestClient.post().uri("/robot/click-once").exchange()
                .expectStatus().isOk().expectBody()
                .jsonPath("$.attemptId").isEqualTo("attempt-1")
                .jsonPath("$.matched").isEqualTo(true)
                .jsonPath("$.clicked").isEqualTo(true)
                .jsonPath("$.x").isEqualTo(11)
                .jsonPath("$.y").isEqualTo(22)
                .jsonPath("$.error").doesNotExist()
                .jsonPath("$.confidence").isEqualTo(0.94)
                .jsonPath("$.matchDurationMs").isEqualTo(16)
                .jsonPath("$.movementDurationMs").isEqualTo(230)
                .jsonPath("$.pathPoints").isEqualTo(15);
    }

    @Test
    void clickOnceReturnsUnmatchedAndFailedLegacyFields() {
        when(robotManager.clickOnce())
                .thenReturn(RobotClickResult.notMatched("attempt-2"))
                .thenReturn(RobotClickResult.failed("attempt-3", "capture failed"));

        webTestClient.post().uri("/robot/click-once").exchange()
                .expectStatus().isOk().expectBody()
                .jsonPath("$.attemptId").isEqualTo("attempt-2")
                .jsonPath("$.matched").isEqualTo(false)
                .jsonPath("$.clicked").isEqualTo(false)
                .jsonPath("$.x").doesNotExist()
                .jsonPath("$.y").doesNotExist()
                .jsonPath("$.error").doesNotExist();
        webTestClient.post().uri("/robot/click-once").exchange()
                .expectStatus().isOk().expectBody()
                .jsonPath("$.attemptId").isEqualTo("attempt-3")
                .jsonPath("$.matched").isEqualTo(false)
                .jsonPath("$.clicked").isEqualTo(false)
                .jsonPath("$.error").isEqualTo("capture failed");
    }

    @Test
    void unexpectedJsonBodyIsIgnored() {
        when(robotManager.clickOnce()).thenReturn(RobotClickResult.notMatched("attempt-4"));

        webTestClient.post().uri("/robot/click-once")
                .header("Content-Type", "application/json")
                .bodyValue("{\"unexpected\":true}")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.attemptId").isEqualTo("attempt-4");
    }
}
