# Local Robot Lab Design

## Goal

Build a local visual target lab for measuring and improving image matching and
mouse-motion models. The lab is served by the existing robot service and uses a
dedicated external target image. It is not designed for third-party challenge or
verification pages.

## Scope

- Keep the existing robot service process, default port, and HTTP endpoints.
- Add a browser lab at `/lab` with a target whose position, scale, brightness,
  contrast, and visual noise can be randomized.
- Load the target image from `./robot-assets/lab-target.png` relative to the
  process working directory. Allow an override with
  `--cloudflare.robot.target-image=<relative-or-absolute-path>`.
- Improve target matching accuracy and runtime for the lab target.
- Replace the current ad hoc movement implementation with a testable cubic
  Bezier path, eased timing, bounded perturbation, and exact endpoint convergence.
- Collect experiment metrics without changing the required request shape of the
  existing robot endpoints.

## Non-Goals and Boundary

- No Cloudflare-specific image, selector, page detection, or tuning is included.
- No third-party verification target is bundled or documented.
- The lab's ground-truth coordinates are used only to score a completed attempt.
  They are never inputs to target detection, path generation, or clicking.
- `/robot/click-once` remains callable as it is today and does not add page-origin
  validation. Its detector is configured with the dedicated lab target image.

## Architecture

### Lab Page

`/lab` is a static browser page served by the robot service. It renders the
external target image in a bounded experiment area. Controls randomize target
position and configured transformations. The page reports attempts, successful
hits, recognition error, recognition duration, path duration, and path point
count.

When the page starts an attempt, it first calls `/robot/click-once` without
publishing the target bounds. The completed response includes an attempt ID.
Only after that response arrives does the page submit `{attemptId, boundingBox}`
to a metrics-only endpoint. Unknown or incomplete attempt IDs are rejected. The
metrics component has no dependency path into the detector, path generator,
driver, or click manager, so ground truth cannot influence the attempt it scores.

### External Target Asset

The repository contains `robot-assets/lab-target.png`, but Maven resources do not
include it in the executable JAR. `CloudflareRobotProperties` exposes
`targetImage`, defaulting to `./robot-assets/lab-target.png`.

The application resolves a relative path against `user.dir`, validates that it is
a readable regular file, and decodes it during service startup. Startup fails
with a message containing the resolved absolute path when validation fails.

The target is a compact, high-contrast bitmap with an asymmetric internal mark.
The asymmetry reduces false positives and makes the best match unambiguous while
remaining suitable for scale and brightness experiments.

`GET /lab/target-image` serves the already validated bytes from the configured
external file, with no classpath fallback. The `/lab` page uses this URL rather
than attempting to access a process-local filesystem path directly. This route
is local lab infrastructure and does not alter the existing robot API.

### Image Matching

Matching uses a coarse-to-fine pipeline:

1. Capture each screen once per attempt and convert it to grayscale once.
2. Search a configurable scale range using a reduced image pyramid to identify
   a small set of candidate regions.
3. Re-evaluate candidates at source resolution around nearby scales.
4. Return the highest-scoring candidate only when it exceeds the configured
   similarity threshold and is sufficiently separated from the runner-up.
5. Translate the matched rectangle center from screen-local coordinates to
   global desktop coordinates.

The match result records center, rectangle, confidence, runner-up margin, and
elapsed time. Existing API fields remain unchanged; these values are optional
additional response fields.

The deterministic accuracy fixture matrix covers scales `0.75` through `1.35`
in `0.05` increments, brightness multipliers `0.75`, `1.0`, and `1.25`, contrast
multipliers `0.8`, `1.0`, and `1.2`, and Gaussian noise sigma values `0`, `4`, and
`8`. Fixtures use seeded randomness and several target positions. The matcher
must accept at least 95% of positive fixtures with center error no greater than
3 pixels, reject all target-free and ambiguous-duplicate fixtures, and require a
runner-up confidence margin of at least `0.04` before clicking.

For speed comparison, both the existing matcher and the new matcher run against
the same fixed fixtures after five warm-up passes. Across twenty measured passes,
the new matcher's median duration must be no more than 70% of the existing
matcher's median on the development machine. This comparison is a dedicated
performance test and is reported separately from normal unit tests.

### Mouse Motion

Path generation is separated from AWT execution so it can be tested without
moving the real cursor. The pure generator returns timestamped points containing
`x`, `y`, and elapsed milliseconds. A path is generated as follows:

1. Read the current pointer position and target center.
2. Select two cubic Bezier control points using the movement direction, distance,
   and a bounded perpendicular offset.
3. Sample the curve by distance-dependent point count.
4. Map normalized time with `e(t) = 3t^2 - 2t^3`, producing smooth acceleration
   and deceleration with a faster middle section.
5. Add seeded, zero-mean perpendicular perturbation bounded by
   `abs(offset(t)) <= maxPerturbation * sin(pi*t)`, so it fades to zero at both
   ends.
6. Clamp points to desktop bounds and force the final point to equal the target.

Movement duration and perturbation are configurable. Generated timestamps are
nondecreasing, the last timestamp is within one scheduler tick of the requested
duration, and normalized eased progress is nondecreasing; screen coordinates are
not required to be monotonic. Seeded randomness is supported in tests. Exact
start and target endpoints are restored after rounding and clamping. The
implementation does not add unconditional overshoot or post-arrival shaking
because those make short movements visibly unstable.

### API Compatibility and Metrics

The existing endpoints remain:

- `POST /robot/start`
- `POST /robot/stop`
- `GET /robot/status`
- `POST /robot/click-once`

Existing JSON fields retain their names and meaning, and `/robot/click-once`
remains a bodyless request. `RobotClickResult` may add optional `attemptId`,
`confidence`, `matchDurationMs`, `movementDurationMs`, and `pathPoints` fields.
Every completed invocation receives an attempt ID, including matched, unmatched,
and failed attempts.

Only after detection and any movement finish does the robot pipeline write an
immutable completed-attempt record containing the detected center, final click
coordinates, confidence, durations, and outcome to a telemetry registry. The
metrics component may read this registry and attach ground truth submitted later
for the same attempt ID. Detector, path generator, driver, and click manager have
no read dependency on ground truth or scored records. A lab-only metrics endpoint
accepts ground truth and exposes aggregate results to `/lab`; it never triggers
movement and rejects unknown or incomplete attempts.

## Error Handling

- Invalid target path or undecodable target image: fail application startup with
  the resolved path and cause.
- No candidate above threshold: return the existing unmatched result and record
  match duration.
- Ambiguous candidates: return unmatched rather than clicking a low-confidence
  location.
- Screen capture or AWT permission failure: preserve the existing error response
  behavior and expose the message through status.
- Interrupted movement: restore the interrupt flag, stop issuing cursor events,
  and report the attempt as failed.

## Testing

- Generate synthetic screenshots from the lab target at several scales,
  positions, brightness levels, and noise levels; assert center error and match
  acceptance.
- Verify unrelated patterns and ambiguous duplicate targets are rejected.
- Run the specified fixture acceptance, rejection, center-error, and median
  runtime criteria; keep the timing comparison separate from regular unit tests.
- Assert timestamped Bezier path start/end, desktop bounds, perturbation
  envelope, nondecreasing eased progress and timestamps, point count, requested
  duration tolerance, and ease-in/ease-out timing.
- Test external path resolution, missing files, invalid images, and configuration
  override.
- Preserve controller tests for all four existing robot endpoints and verify new
  response fields remain additive, the click-once request stays bodyless, and all
  existing response-field semantics are unchanged.
- Verify every completed matched, unmatched, and failed attempt has an ID;
  pre-completion and unknown-ID ground-truth submissions are rejected; submitted
  bounds cannot change stored detection or click results.
- Verify `GET /lab/target-image` serves bytes from the configured external path
  and has no classpath fallback.
- Build the executable JAR and inspect its entries to confirm the target PNG is
  absent.

## Delivery

The deliverable includes the executable JAR, the separate `robot-assets`
directory, updated startup instructions, automated tests, and a manual lab run
that demonstrates randomized target recognition and clicking on macOS after the
required Accessibility and Screen Recording permissions are granted.
