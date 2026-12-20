// JDK 21. Run from the repository root. See docs/validation/round2-edge-cases.md.
import app.saakshi.core.CrashDetectionEvent;
import app.saakshi.core.CrashDetector;
import app.saakshi.core.CrashSample;

import java.util.List;

/** Replay generated samples through the app's actual detector. No Android, calls or writes. */
public final class DetectorMatrix {
    private static final int STEP = 20, GPS_PERIOD = 1_000, RUNS = GPS_PERIOD / STEP;
    private enum Change { NONE, ROTATING, RESUME, GAP, FREEZE_GPS, UNKNOWN_SPEED }
    private record Scenario(String name, double beforeKmh, double peakG, double afterKmh,
                            int stopMs, Change change, int expectedSuspicions,
                            int expectedCancellations, int expectedCountdowns) {}
    private record Outcome(int suspectedMs, int cancelledMs, int countdownMs) {}

    // The first two labels intentionally yield identical input. Counts describe v1.6
    // behavior, including known failure modes. They are not desired clinical outcomes.
    private static final List<Scenario> CASES = List.of(
        new Scenario("rider_and_phone_stop", 30, 7, 0, 1000, Change.NONE, 50, 0, 50),
        new Scenario("only_phone_stops", 30, 7, 0, 1000, Change.NONE, 50, 0, 50),
        new Scenario("phone_drop_walking", 4, 7, 0, 1000, Change.NONE, 0, 0, 0),
        new Scenario("slow_impact", 12, 7, 0, 1000, Change.NONE, 0, 0, 0),
        new Scenario("speed_boundary", 15, 7, 0, 1000, Change.NONE, 0, 0, 0),
        new Scenario("impact_boundary", 30, 4, 0, 1000, Change.NONE, 0, 0, 0),
        new Scenario("still_rolling", 30, 7, 3, 1000, Change.NONE, 0, 0, 0),
        new Scenario("bump_at_speed", 30, 7, 30, 1000, Change.NONE, 0, 0, 0),
        new Scenario("braking_only", 30, 1.3, 0, 1000, Change.NONE, 0, 0, 0),
        new Scenario("continued_rotation", 30, 7, 0, 1000, Change.ROTATING, 50, 50, 0),
        new Scenario("ride_resumed", 30, 7, 0, 1000, Change.RESUME, 50, 50, 0),
        new Scenario("motion_gap", 30, 7, 0, 1000, Change.GAP, 50, 50, 0),
        new Scenario("stale_gps", 30, 7, 0, 1000, Change.FREEZE_GPS, 50, 50, 0),
        new Scenario("speed_unavailable", 30, 7, 0, 1000, Change.UNKNOWN_SPEED, 50, 50, 0),
        new Scenario("stop_near_deadline", 30, 7, 0, 4900, Change.NONE, 6, 0, 6),
        new Scenario("stop_after_deadline", 30, 7, 0, 5020, Change.NONE, 0, 0, 0)
    );

    private static Outcome replay(Scenario s, int phase) {
        var detector = new CrashDetector();
        int suspected = -1, cancelled = -1, countdown = -1;
        for (int t = -4000; t <= 33_000; t += STEP) {
            if (s.change == Change.GAP && t >= 3000 && t < 5000) continue;
            int sampleTime = s.change == Change.FREEZE_GPS ? Math.min(t, 3000) : t;
            int fix = sampleTime - Math.floorMod(sampleTime - s.stopMs - phase, GPS_PERIOD);
            double speed = fix < s.stopMs ? s.beforeKmh : s.afterKmh;
            if (s.change == Change.RESUME && fix >= 3000) speed = s.beforeKmh;
            if (s.change == Change.UNKNOWN_SPEED && t >= 3000) speed = Double.NaN;
            double gyro = t >= 0 && (t < s.stopMs || s.change == Change.ROTATING) ? 3.0 : 0.03;
            var event = detector.process(new CrashSample(
                10_000L + t, t == 0 ? s.peakG : 1.0, gyro, speed / 3.6, null, t - fix));
            if (event instanceof CrashDetectionEvent.Suspected) suspected = t;
            if (event instanceof CrashDetectionEvent.CancelledToRiding) cancelled = t;
            if (event instanceof CrashDetectionEvent.StartCountdown) countdown = t;
        }
        return new Outcome(suspected, cancelled, countdown);
    }

    public static void main(String[] args) {
        System.out.println("case,runs,suspected,cancelled,countdowns,earliest_ms,latest_ms");
        for (var s : CASES) {
            int suspected = 0, cancelled = 0, countdowns = 0, min = Integer.MAX_VALUE, max = -1;
            for (int phase = 0; phase < GPS_PERIOD; phase += STEP) {
                var result = replay(s, phase);
                if (result.suspectedMs >= 0) suspected++;
                if (result.cancelledMs >= 0) cancelled++;
                if (result.countdownMs >= 0) {
                    countdowns++;
                    min = Math.min(min, result.countdownMs);
                    max = Math.max(max, result.countdownMs);
                    int expected = s.stopMs + phase + 10_000;
                    if (result.countdownMs != expected)
                        throw new AssertionError(s.name + " phase " + phase + " timing " + result);
                }
            }
            System.out.printf("%s,%d,%d,%d,%d,%s,%s%n", s.name, RUNS, suspected, cancelled,
                countdowns, countdowns == 0 ? "" : min, countdowns == 0 ? "" : max);
            if (suspected != s.expectedSuspicions || cancelled != s.expectedCancellations ||
                    countdowns != s.expectedCountdowns)
                throw new AssertionError("Review changed behavior in " + s.name);
        }
    }
}
