package com.example.mdaproject.domain.simulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Arrays;

/** A synthetic straight TEST_ line, 1000 m long with stops at 0, 500 and 1000 m. */
public class SimulationEngineTest {

    private static final double DEGREES_PER_METER = 180 / (Math.PI * 6_371_000);

    private static RouteLine line(String code, boolean reversed) {
        double[] latitudes = new double[3];
        for (int i = 0; i < 3; i++) {
            latitudes[i] = 24.9 + (reversed ? 2 - i : i) * 500 * DEGREES_PER_METER;
        }
        return new RouteLine("TEST_R_" + code, "TEST_R", latitudes, new double[]{67, 67, 67},
                Arrays.asList(new RouteLine.Anchor("TEST_1", 0, 0),
                        new RouteLine.Anchor("TEST_2", 1, 1),
                        new RouteLine.Anchor("TEST_3", 2, 2)));
    }

    private static SimulationEngine engine(double fraction) {
        return new SimulationEngine(Arrays.asList(line("A", false), line("B", true)),
                Arrays.asList(new BusStart("TEST_BUS", "RED", "TEST_R_A", fraction)));
    }

    private static BusFrame only(SimulationEngine engine) {
        return engine.snapshot().get(0);
    }

    @Test
    public void startsAtItsFractionOfTheLine() {
        BusFrame bus = only(engine(0.15));
        assertEquals(150, bus.distanceAlongMeters, 0.5);
        assertEquals("TEST_2", bus.nextStopId);
        assertEquals(BusFrame.Status.MOVING, bus.status);
        assertNull(bus.currentStopId);
    }

    @Test
    public void movesAtThirtyKilometresPerHour() {
        SimulationEngine engine = engine(0.15);
        engine.tick(6_000);
        assertEquals(200, only(engine).distanceAlongMeters, 0.5);
    }

    @Test
    public void waitsAtAStopThenDrivesOn() {
        SimulationEngine engine = engine(0.15);
        engine.tick(42_000 + 5_000); // 350 m takes 42 s
        assertEquals(BusFrame.Status.STOPPED_AT_STOP, only(engine).status);
        assertEquals("TEST_2", only(engine).currentStopId);
        assertEquals("TEST_3", only(engine).nextStopId);
        assertEquals(0, only(engine).speedKmh, 0);

        engine.tick(10_000 + 6_000);
        assertEquals(BusFrame.Status.MOVING, only(engine).status);
        assertEquals(550, only(engine).distanceAlongMeters, 1);
    }

    @Test
    public void turnsBackAfterTheLastStop() {
        SimulationEngine engine = engine(0.60);
        engine.tick(48_000 + 1_000); // 400 m takes 48 s
        assertEquals(BusFrame.Status.TERMINAL_DWELL, only(engine).status);
        assertNull(only(engine).nextStopId);

        engine.tick(44_000 + 6_000);
        BusFrame bus = only(engine);
        assertEquals("TEST_R_B", bus.directionId);
        assertEquals(50, bus.distanceAlongMeters, 1);
        assertEquals(1, bus.tripSequence);
        assertEquals(180, bus.bearingDegrees, 0.5);
    }
}
