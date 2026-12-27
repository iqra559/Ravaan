package com.example.mdaproject.domain.tracking;

import com.example.mdaproject.domain.simulation.RouteLine;
import com.example.mdaproject.domain.simulation.SimulationEngine;

/**
 * Arrival time at a stop (spec section 9.3):
 * remaining distance / cruise speed + current wait + waits at the stops in between.
 */
public final class Eta {

    public final long seconds;
    /** 0 while the bus is at the stop, 1 when the stop is its next one. */
    public final int stopsAway;

    private Eta(long seconds, int stopsAway) {
        this.seconds = seconds;
        this.stopsAway = stopsAway;
    }

    /** Whole minutes rounded up, or 0 for "arriving" (less than a minute). */
    public long minutes() {
        return seconds < 60 ? 0 : (seconds + 59) / 60;
    }

    /** The position of a stop on a line, or -1. */
    public static int indexOfSequence(RouteLine line, int sequence) {
        for (int i = 0; i < line.stopCount(); i++) {
            if (line.stopSequence(i) == sequence) {
                return i;
            }
        }
        return -1;
    }

    /**
     * @param line   the line of the bus's direction
     * @param target index of the stop on that line
     * @return null if the bus is not coming to that stop on this trip
     */
    public static Eta to(LiveBus bus, RouteLine line, int target) {
        boolean waiting = !bus.status.equals("MOVING");
        if (waiting && indexOfSequence(line, bus.currentStopSequenceNo) == target) {
            return new Eta(0, 0);
        }
        // At the last stop the bus is turning round: no estimate for the way back.
        int next = indexOfSequence(line, bus.nextStopSequenceNo);
        if (next < 0 || target < next || bus.cruiseSpeedKmh <= 0) {
            return null;
        }
        double metres = Math.max(0, line.stopMeters(target) - bus.distanceAlongMeters);
        double seconds = metres / (bus.cruiseSpeedKmh / 3.6)
                + (waiting ? bus.dwellRemainingMs / 1000.0 : 0)
                + (target - next) * (SimulationEngine.STOP_DWELL_MS / 1000.0);
        return new Eta(Math.round(seconds), target - next + 1);
    }
}
