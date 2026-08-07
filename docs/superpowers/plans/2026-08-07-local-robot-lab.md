# Local Robot Lab Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a local `/lab` target page, external target-image loading, faster and more accurate lab-target matching, measurable telemetry, and a testable natural mouse-motion model while preserving the existing robot API.

**Architecture:** The existing service remains the composition root and keeps the four `/robot` endpoints. New focused components own external image loading, coarse-to-fine matching, timestamped Bezier path generation, movement execution, and one-way lab telemetry; the browser lab renders the validated external target through a local endpoint and submits ground truth only after an attempt completes.

**Tech Stack:** Java 24 source target built and run with installed JDK 25, Spring Boot WebFlux 3.5, JavaCV/OpenCV, AWT Robot, JUnit 5, AssertJ, WebTestClient, HTML/CSS/JavaScript.

---

### Task 1: Dedicated Lab Target Asset

**Files:**
- Create: `robot-assets/lab-target.png`
- Create: `src/test/java/com/guoshengkai/cloudflarefaker/robot/LabTargetAssetTest.java`

- [ ] **Step 1: Write a failing asset-contract test**

Assert the external PNG exists and decodes as exactly 48 by 48 pixels with an alpha channel whose pixels are all fully opaque. Assert border pixels `(8,8)` and `(39,39)` have luminance below 40, center pixel `(24,24)` has luminance below 40, background pixel `(2,2)` has luminance above 245, and asymmetric marker pixel `(34,13)` has luminance below 40 while its horizontal mirror `(13,13)` has luminance above 245.

- [ ] **Step 2: Run the test and verify RED**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q -Dtest=LabTargetAssetTest test`

Expected: FAIL because `robot-assets/lab-target.png` is absent.

- [ ] **Step 3: Create the target PNG**

Generate a 48 by 48 RGBA target bitmap with fully opaque white background, a dark 32 by 32 square border, central dot, and asymmetric upper-right marker satisfying the exact assertions. Keeping the background opaque makes grayscale template matching independent of browser compositing behavior.

- [ ] **Step 4: Run the asset test**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q -Dtest=LabTargetAssetTest test`

Expected: PASS. Keep the asset outside `src/main/resources`; no POM resource change is needed.

### Task 2: External Target Image Configuration

**Files:**
- Create: `src/main/java/com/guoshengkai/cloudflarefaker/robot/TargetImageAsset.java`
- Create: `src/main/java/com/guoshengkai/cloudflarefaker/robot/TargetImageLoader.java`
- Modify: `src/main/java/com/guoshengkai/cloudflarefaker/robot/CloudflareRobotProperties.java`
- Modify: `src/main/java/com/guoshengkai/cloudflarefaker/robot/ComputerCloudflareRobotDriver.java`
- Modify: `src/main/java/com/guoshengkai/cloudflarefakerrobot/RobotServiceApplication.java`
- Test: `src/test/java/com/guoshengkai/cloudflarefaker/robot/TargetImageLoaderTest.java`

- [ ] **Step 1: Write failing path-resolution and validation tests**

Test that `./robot-assets/lab-target.png` resolves against an injected working directory, a configured absolute path remains absolute, missing files include the resolved path in the exception, and non-image bytes are rejected.

- [ ] **Step 2: Run the focused test and verify RED**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q -Dtest=TargetImageLoaderTest test`

Expected: compilation failure because `TargetImageLoader` and `targetImage` do not exist.

- [ ] **Step 3: Implement minimal external loading**

Add `targetImage = "./robot-assets/lab-target.png"` to properties. Implement a loader tested exclusively with temporary paths that resolves against an injected working directory, requires a readable regular file, decodes with `ImageIO.read`, and returns an immutable `TargetImageAsset` containing decoded image, original bytes, media type, and resolved path. Throw `IllegalStateException` containing the absolute path on failure.

- [ ] **Step 4: Wire the validated target into service beans**

Construct one validated target asset bean during startup and inject it only into `ComputerCloudflareRobotDriver`. Defer lab-controller injection until Task 7. Do not call `FileUtil.readImageFromResource` and do not add a classpath fallback.

- [ ] **Step 5: Run focused and existing service tests**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q -Dtest=TargetImageLoaderTest,RobotControllerTest test`

Expected: PASS.

### Task 3: Coarse-to-Fine Match Result and Matcher

**Files:**
- Create: `src/main/java/com/guoshengkai/cloudflarefaker/robot/screen/ImageMatch.java`
- Create: `src/main/java/com/guoshengkai/cloudflarefaker/robot/screen/CoarseToFineImageMatcher.java`
- Modify: `src/main/java/com/guoshengkai/cloudflarefaker/robot/CloudflareRobotProperties.java`
- Test: `src/test/java/com/guoshengkai/cloudflarefaker/robot/screen/CoarseToFineImageMatcherTest.java`
- Test: `src/test/java/com/guoshengkai/cloudflarefaker/robot/screen/ImageMatcherPerformanceTest.java`

- [ ] **Step 1: Write deterministic positive fixture tests**

Programmatically compose the target into 800 by 600 synthetic screenshots at positions `(80,90)`, `(380,260)`, and `(690,480)` with seeds `1701`, `1702`, and `1703`; enumerate scales `0.75, 0.80, ..., 1.35`, brightness `0.75/1.0/1.25`, contrast `0.8/1.0/1.2`, and Gaussian noise sigma `0/4/8`. This produces 1053 positive fixtures. Require at least 1001 accepted fixtures (95%) and require every accepted fixture to have center error at most 3 pixels.

- [ ] **Step 2: Write deterministic rejection tests**

Assert every target-free fixture and every fixture containing two similarly scored non-overlapping targets is rejected when runner-up margin is below `0.04`. Define runner-up after non-maximum suppression removes candidate rectangles whose intersection-over-union with the best rectangle exceeds `0.30`, preventing neighboring peaks from the same target from being treated as ambiguity.

- [ ] **Step 3: Run matcher tests and verify RED**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q -Dtest=CoarseToFineImageMatcherTest test`

Expected: compilation failure because matcher types are absent.

- [ ] **Step 4: Implement `ImageMatch`**

Return top-left, center, width, height, scale, confidence, runner-up confidence, and elapsed milliseconds from an immutable result type.

- [ ] **Step 5: Implement coarse candidate search**

Add configurable `minScale=0.75`, `maxScale=1.35`, `scaleStep=0.05`, `runnerUpMargin=0.04`, and coarse reduction settings to `CloudflareRobotProperties`. Convert source and target to grayscale once, downsample source for coarse scale scanning, retain the strongest bounded candidate set, and release all native OpenCV objects deterministically.

- [ ] **Step 6: Implement full-resolution refinement**

Refine around coarse candidate rectangles and nearby scales, compute best and runner-up scores, reject below threshold or margin, and return center coordinates.

- [ ] **Step 7: Run matcher tests and tune only within fixture constraints**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q -Dtest=CoarseToFineImageMatcherTest test`

Expected: PASS with the specified acceptance and rejection criteria.

- [ ] **Step 8: Add an opt-in performance comparison**

Compare the existing `ImageFinder.findImgMultiScale` with the new matcher on the same fixed six-fixture subset after five warm-ups and twenty measured passes. The subset uses positions `(80,90)`, `(380,260)`, `(690,480)` at scales `0.80` and `1.30`, seed `1702`, brightness `1.0`, contrast `1.0`, and noise sigma `4`. Gate the test with `matcher.performance.enabled`; when enabled, assert the new median is at most 70% of baseline rather than only printing values.

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q -Dtest=ImageMatcherPerformanceTest -Dmatcher.performance.enabled=true test`

Expected: PASS with both medians reported and the ratio assertion enforced.

### Task 4: Timestamped Bezier Mouse Path

**Files:**
- Create: `src/main/java/com/guoshengkai/cloudflarefaker/robot/mouse/MousePathPoint.java`
- Create: `src/main/java/com/guoshengkai/cloudflarefaker/robot/mouse/MousePathOptions.java`
- Create: `src/main/java/com/guoshengkai/cloudflarefaker/robot/mouse/BezierMousePathGenerator.java`
- Test: `src/test/java/com/guoshengkai/cloudflarefaker/robot/mouse/BezierMousePathGeneratorTest.java`

- [ ] **Step 1: Write failing endpoint and timing tests**

Assert exact start and target endpoints, nondecreasing timestamps, final timestamp within one scheduler tick of requested duration, and all points inside supplied desktop bounds.

- [ ] **Step 2: Write failing easing and perturbation tests**

Test package-private pure `smoothstep(t)` directly against `3t^2 - 2t^3`. Generate an unperturbed base curve separately, then compare seeded perturbed points against it. Assert endpoint-zero perturbation, `abs(offset) <= maxPerturbation * sin(pi*t)`, seeded repeatability, sampled signed-offset mean within 10% of the configured cap across 100 seeds, distance-dependent point count within configured bounds, and faster middle timing.

- [ ] **Step 3: Run tests and verify RED**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q -Dtest=BezierMousePathGeneratorTest test`

Expected: compilation failure because path types are absent.

- [ ] **Step 4: Implement immutable path data and options**

Represent each point as integer `x/y` plus elapsed milliseconds. Options carry duration, scheduler tick, point count bounds, perturbation cap, desktop bounds, and injected `RandomGenerator`.

- [ ] **Step 5: Implement cubic Bezier geometry and eased sampling**

Choose two bounded control points along the movement direction with seeded perpendicular offsets. Expose separate package-private pure stages for base-curve sampling and perturbation, apply smoothstep easing, clamp, and restore exact endpoints.

- [ ] **Step 6: Run tests and refactor**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q -Dtest=BezierMousePathGeneratorTest test`

Expected: PASS.

### Task 5: Driver Integration and Additive Attempt Results

**Files:**
- Modify: `src/main/java/com/guoshengkai/cloudflarefaker/robot/CloudflareRobotDriver.java`
- Modify: `src/main/java/com/guoshengkai/cloudflarefaker/robot/ComputerCloudflareRobotDriver.java`
- Modify: `src/main/java/com/guoshengkai/cloudflarefaker/robot/ComputerRobot.java`
- Modify: `src/main/java/com/guoshengkai/cloudflarefaker/robot/CloudflareRobotManager.java`
- Modify: `src/main/java/com/guoshengkai/cloudflarefaker/robot/RobotClickResult.java`
- Create: `src/main/java/com/guoshengkai/cloudflarefaker/robot/RobotDetection.java`
- Create: `src/main/java/com/guoshengkai/cloudflarefaker/robot/RobotMovement.java`
- Create: `src/main/java/com/guoshengkai/cloudflarefaker/robot/mouse/MousePathExecutor.java`
- Test: `src/test/java/com/guoshengkai/cloudflarefaker/robot/CloudflareRobotManagerTest.java`
- Test: `src/test/java/com/guoshengkai/cloudflarefaker/robot/ComputerCloudflareRobotDriverTest.java`
- Test: `src/test/java/com/guoshengkai/cloudflarefaker/robot/mouse/MousePathExecutorTest.java`

- [ ] **Step 1: Extend fake-driver tests first**

First define the wished-for interface in tests: `RobotDetection detect(double similarity)` and `RobotMovement click(RobotDetection detection)`, while retaining `sleep(int)`. Assert matched, unmatched, and failed results each receive an attempt ID; existing `matched`, `clicked`, `x`, `y`, and `error` semantics remain unchanged. Preserve `x/y` as the final requested click coordinates; separately establish that the new matcher requests the matched rectangle center in global desktop coordinates. Matched results include confidence, match duration, movement duration, and path point count.

- [ ] **Step 2: Run tests and verify RED**

Write `MousePathExecutorTest` before its implementation, with fake movement and sleep callbacks proving elapsed-delta scheduling and that interruption stops later points and restores the interrupt flag.

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q -Dtest=CloudflareRobotManagerTest,ComputerCloudflareRobotDriverTest,MousePathExecutorTest test`

Expected: compilation or assertion failure because detailed driver results do not exist.

- [ ] **Step 3: Introduce a detailed driver attempt result**

Implement `RobotDetection` as the optional global-center match plus confidence and match duration, and `RobotMovement` as final global coordinates, duration, and path point count. Change the driver to the exact `detect`, `click`, and `sleep` signatures proven by the tests.

- [ ] **Step 4: Execute timestamped paths through AWT**

Move `ComputerRobot` along generated points using `MousePathExecutor` and elapsed-time deltas. Add executor tests with fake movement/sleep callbacks proving interruption stops later points and restores the interrupt flag. Remove the old unconditional overshoot and final shake path from the lab execution route.

- [ ] **Step 5: Add result metadata without changing old fields**

Generate a UUID attempt ID at invocation start and return it for every outcome. Add nullable metadata getters and keep old factories or equivalent compatibility behavior.

- [ ] **Step 6: Run focused and controller tests**

Add driver fixtures for monitors with positive and negative origin bounds and assert local matched centers translate to global desktop centers before clicking. Add WebTestClient coverage for all four legacy mappings: `POST /robot/start`, `POST /robot/stop`, `GET /robot/status`, and bodyless `POST /robot/click-once`. Assert legacy response fields for matched, unmatched, and failed click calls; unexpected JSON bodies are ignored because the endpoint has no request-body parameter.

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q -Dtest=CloudflareRobotManagerTest,ComputerCloudflareRobotDriverTest,RobotControllerTest test`

Expected: PASS.

### Task 6: One-Way Attempt Telemetry

**Files:**
- Create: `src/main/java/com/guoshengkai/cloudflarefakerrobot/lab/AttemptTelemetryRegistry.java`
- Create: `src/main/java/com/guoshengkai/cloudflarefakerrobot/lab/AttemptScoreReader.java`
- Create: `src/main/java/com/guoshengkai/cloudflarefakerrobot/lab/LabScore.java`
- Create: `src/main/java/com/guoshengkai/cloudflarefaker/robot/CompletedAttempt.java`
- Create: `src/main/java/com/guoshengkai/cloudflarefaker/robot/CompletedAttemptSink.java`
- Modify: `src/main/java/com/guoshengkai/cloudflarefaker/robot/CloudflareRobotManager.java`
- Modify: `src/main/java/com/guoshengkai/cloudflarefakerrobot/RobotServiceApplication.java`
- Test: `src/test/java/com/guoshengkai/cloudflarefakerrobot/lab/AttemptTelemetryRegistryTest.java`
- Test: `src/test/java/com/guoshengkai/cloudflarefakerrobot/lab/TelemetryDependencyBoundaryTest.java`
- Test: `src/test/java/com/guoshengkai/cloudflarefaker/robot/CloudflareRobotManagerTest.java`

- [ ] **Step 1: Write failing registry isolation tests**

Assert only completed immutable attempts can be registered, unknown and incomplete IDs cannot be scored, duplicate ground-truth submission is rejected, and scoring never mutates the completed detection/click record.

- [ ] **Step 2: Run tests and verify RED**

Before production wiring, add manager sink-ordering tests and `TelemetryDependencyBoundaryTest`. Require the boundary test to inspect fields, constructors, declared methods, method parameters and return types, implemented interfaces, superclass types, and generic signatures. Matcher, path generator, and driver may not reference lab packages, `AttemptScoreReader`, or `CompletedAttemptSink`; manager may reference only the core `CompletedAttemptSink`.

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q -Dtest=AttemptTelemetryRegistryTest,TelemetryDependencyBoundaryTest,CloudflareRobotManagerTest test`

Expected: compilation failure because telemetry types are absent.

- [ ] **Step 3: Implement bounded in-memory telemetry**

Define core-owned immutable `CompletedAttempt` and write-only `CompletedAttemptSink.record(CompletedAttempt)`. Store immutable completed records in a thread-safe size-bounded registry implementing the sink. Expose lookup/scoring only through lab-facing `AttemptScoreReader`. Attach one ground-truth rectangle after completion and calculate center error plus hit/miss from stored final coordinates.

- [ ] **Step 4: Wire one-way completion recording**

Inject only `CompletedAttemptSink` into a new manager constructor while preserving the existing two-argument constructor by delegating to a no-op sink. Make the previously failing ordered fake-driver tests pass: the sink is called exactly once and after detection/movement has ended for matched, unmatched, failed, and interrupted attempts. Make the full-signature reflection boundary test pass; only the manager may reference the core sink.

- [ ] **Step 5: Run focused tests**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q -Dtest=AttemptTelemetryRegistryTest,TelemetryDependencyBoundaryTest,CloudflareRobotManagerTest test`

Expected: PASS.

### Task 7: Local Lab HTTP API and Page

**Files:**
- Create: `src/main/java/com/guoshengkai/cloudflarefakerrobot/lab/LabController.java`
- Create: `src/main/resources/static/lab.html`
- Test: `src/test/java/com/guoshengkai/cloudflarefakerrobot/lab/LabControllerTest.java`

- [ ] **Step 1: Write failing WebFlux endpoint tests**

Assert `GET /lab` returns the page, `GET /lab/target-image` returns exact configured external PNG bytes and content type, and score submission rejects unknown IDs.

- [ ] **Step 2: Run tests and verify RED**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q -Dtest=LabControllerTest test`

Expected: FAIL because routes are absent.

- [ ] **Step 3: Implement lab endpoints**

Serve the static page, validated target bytes, post-attempt ground-truth submission, and aggregate metrics. Keep these routes under `/lab` and do not alter existing robot mappings.

- [ ] **Step 4: Build the functional lab page**

Render a bounded experiment field with target-image transformations for randomized position, scale, brightness, contrast, and seeded canvas noise. Provide controls to randomize and invoke the existing bodyless `/robot/click-once`; submit bounds only after the response returns and display confidence, durations, path points, center error, and hit rate.

- [ ] **Step 5: Run controller tests**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q -Dtest=LabControllerTest,RobotControllerTest test`

Expected: PASS.

### Task 8: Documentation, Full Verification, and Packaging

**Files:**
- Modify: `README.md`
- Verify: `target/Cloudflare-Faker-0.0.1-SNAPSHOT.jar`

- [ ] **Step 1: Update usage documentation**

Document the `robot-assets` directory requirement, relative-path resolution, override flag, `/lab` URL, unchanged curl calls, metrics fields, Java 25 invocation, macOS permissions, and rebuild command.

- [ ] **Step 2: Run all focused lab tests**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q -Dtest=TargetImageLoaderTest,LabTargetAssetTest,CoarseToFineImageMatcherTest,BezierMousePathGeneratorTest,MousePathExecutorTest,CloudflareRobotManagerTest,ComputerCloudflareRobotDriverTest,AttemptTelemetryRegistryTest,TelemetryDependencyBoundaryTest,LabControllerTest,RobotControllerTest test`

Expected: PASS.

- [ ] **Step 3: Run the complete test suite**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q test`

Expected: PASS.

- [ ] **Step 4: Build the executable JAR**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./mvnw -q package`

Expected: PASS and refreshed `target/Cloudflare-Faker-0.0.1-SNAPSHOT.jar`.

- [ ] **Step 5: Verify target image exclusion**

Run: `jar tf target/Cloudflare-Faker-0.0.1-SNAPSHOT.jar | rg 'lab-target|robot-assets'`

Expected: no output and exit status 1.

- [ ] **Step 6: Start and smoke-test the service**

Run from the repository root so `./robot-assets` resolves correctly:

```bash
JAVA_HOME=$(/usr/libexec/java_home -v 25) java -jar target/Cloudflare-Faker-0.0.1-SNAPSHOT.jar --cloudflare-faker.mode=robot
```

Capture the PID, poll `curl -fsS http://127.0.0.1:18080/robot/status` until ready, assert `curl -fsS http://127.0.0.1:18080/lab` contains the lab title, and assert `curl -fsS -o /tmp/cloudflare-faker-lab-target.png http://127.0.0.1:18080/lab/target-image` succeeds. Stop that exact PID with `kill` and wait for clean exit. Perform cursor movement/click verification separately because it requires macOS Accessibility and Screen Recording permissions.

- [ ] **Step 7: Check the final diff**

Run: `git diff --check`

Expected: no output.
