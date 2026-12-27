package com.example.mdaproject.domain.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.example.mdaproject.domain.simulation.RouteLine;

import org.junit.Test;

import java.util.Arrays;

/** A synthetic TEST_ line with stops at 0, 500, 1000 and 1500 m. */
public class EtaTest {

    private static final double DEGREES_PER_METER = 180 / (Math.PI * 6_371_000);

    private final RouteLine line = line();

    private static RouteLine line() {
        double[] latitudes = new double[4];
        RouteLine.Anchor[] stops = new RouteLine.Anchor[4];
        for (int i = 0; i < 4; i++) {
            latitudes[i] = 24.9 + i * 500 * DEGREES_PER_METER;
            stops[i] = new RouteLine.Anchor("TEST_" + i, i, i);
        }
        return new RouteLine("TEST_R_A", "TEST_R", latitudes, new double[]{67, 67, 67, 67},
                Arrays.asList(stops));
    }

    private static LiveBus moving(double metres, int next) {
        LiveBus bus = new LiveBus();
        bus.status = "MOVING";
        bus.cruiseSpeedKmh = 36; // 10 m/s
        bus.distanceAlongMeters = metres;
        bus.nextStopSequenceNo = next;
        return bus;
    }

    @Test
    public void addsTravelTimeAndTheStopsInBetween() {
        Eta eta = Eta.to(moving(100, 1), line, 3);
        assertEquals(140 + 30, eta.seconds); // 1400 m and two 15 s stops
        assertEquals(3, eta.stopsAway);
        assertEquals(3, eta.minutes());
    }

    @Test
    public void addsTheRemainingWaitAtTheCurrentStop() {
        LiveBus bus = moving(500, 2);
        bus.status = "STOPPED_AT_STOP";
        bus.currentStopSequenceNo = 1;
        bus.dwellRemainingMs = 10_000;
        assertEquals(50 + 10, Eta.to(bus, line, 2).seconds);
        assertEquals(0, Eta.to(bus, line, 1).stopsAway);
        assertEquals(0, Eta.to(bus, line, 1).minutes());
    }

    @Test
    public void passedStopsAndTheTurnRoundHaveNoEstimate() {
        assertNull(Eta.to(moving(600, 2), line, 1));
        LiveBus atEnd = moving(1500, -1);
        atEnd.status = "TERMINAL_DWELL";
        atEnd.currentStopSequenceNo = 3;
        assertNull(Eta.to(atEnd, line, 1));
    }

    @Test
    public void statesFollowTheirOrderOfImportance() {
        assertEquals(LiveState.OFFLINE, LiveState.evaluate(false, "RUNNING", 0, true));
        assertEquals(LiveState.NOT_RUNNING, LiveState.evaluate(true, "STOPPED", 99_000, true));
        assertEquals(LiveState.STALE, LiveState.evaluate(true, "RUNNING", 30_001, true));
        assertEquals(LiveState.RUNNING, LiveState.evaluate(true, "RUNNING", 30_000, true));
        assertEquals(LiveState.PAUSED, LiveState.evaluate(true, "PAUSED", 0, true));
    }
}
