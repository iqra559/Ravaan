package com.example.mdaproject.domain.simulation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Moves the buses along their lines (spec section 8.3): drive to the next stop, wait there, and at
 * the last stop wait longer and turn back. Not thread safe: one thread owns it.
 */
public final class SimulationEngine {

    public static final double SPEED_KMH = 30;
    public static final long STOP_DWELL_MS = 15_000;
    public static final long TERMINAL_LAYOVER_MS = 45_000;

    private static final double SPEED_METERS_PER_MS = SPEED_KMH / 3.6 / 1000;

    private static final class Bus {
        BusStart start;
        RouteLine line;
        double distance;
        /** Index of the stop being driven to. */
        int nextStop;
        /** Index of the stop being waited at, meaningful while a timer runs. */
        int atStop;
        long dwellMs;
        long terminalMs;
        int trip;
    }

    private final Map<String, RouteLine> lines = new HashMap<>();
    private final List<Bus> buses = new ArrayList<>();

    public SimulationEngine(List<RouteLine> routeLines, List<BusStart> starts) {
        for (RouteLine line : routeLines) {
            lines.put(line.directionId, line);
        }
        for (BusStart start : starts) {
            RouteLine line = lines.get(start.directionId);
            if (line == null || !lines.containsKey(opposite(line))) {
                throw new IllegalArgumentException("Missing direction for " + start.busId);
            }
            Bus bus = new Bus();
            bus.start = start;
            bus.line = line;
            place(bus, start.fraction * line.length());
            buses.add(bus);
        }
    }

    private static void place(Bus bus, double distance) {
        bus.distance = distance;
        for (int i = 0; i < bus.line.stopCount(); i++) {
            if (Math.abs(bus.line.stopMeters(i) - distance) <= 1) {
                bus.distance = bus.line.stopMeters(i);
                bus.nextStop = i;
                arrive(bus);
                return;
            }
            if (bus.line.stopMeters(i) > distance) {
                bus.nextStop = i;
                return;
            }
        }
    }

    /** Advances every bus by the time that has really passed. */
    public void tick(long elapsedMs) {
        for (Bus bus : buses) {
            advance(bus, elapsedMs);
        }
    }

    private void advance(Bus bus, long budget) {
        // The guard stops a bad line from looping for ever.
        for (int guard = 0; budget > 0 && guard < 100; guard++) {
            if (bus.dwellMs > 0) {
                long used = Math.min(budget, bus.dwellMs);
                bus.dwellMs -= used;
                budget -= used;
            } else if (bus.terminalMs > 0) {
                long used = Math.min(budget, bus.terminalMs);
                bus.terminalMs -= used;
                budget -= used;
                if (bus.terminalMs == 0) {
                    turnBack(bus);
                }
            } else {
                double target = bus.line.stopMeters(bus.nextStop);
                double reach = budget * SPEED_METERS_PER_MS;
                if (bus.distance + reach < target) {
                    bus.distance += reach;
                    budget = 0;
                } else {
                    budget -= Math.round((target - bus.distance) / SPEED_METERS_PER_MS);
                    bus.distance = target;
                    arrive(bus);
                }
            }
        }
    }

    private static void arrive(Bus bus) {
        bus.atStop = bus.nextStop;
        if (bus.atStop == bus.line.stopCount() - 1) {
            bus.terminalMs = TERMINAL_LAYOVER_MS;
        } else {
            bus.dwellMs = STOP_DWELL_MS;
            bus.nextStop = bus.atStop + 1;
        }
    }

    private void turnBack(Bus bus) {
        bus.line = lines.get(opposite(bus.line));
        bus.distance = 0;
        bus.nextStop = 1;
        bus.trip++;
    }

    private static String opposite(RouteLine line) {
        return line.routeId + (line.directionId.endsWith("_A") ? "_B" : "_A");
    }

    public List<BusFrame> snapshot() {
        List<BusFrame> frames = new ArrayList<>(buses.size());
        for (Bus bus : buses) {
            BusFrame frame = new BusFrame();
            frame.busId = bus.start.busId;
            frame.serviceType = bus.start.serviceType;
            frame.routeId = bus.line.routeId;
            frame.directionId = bus.line.directionId;
            frame.status = bus.terminalMs > 0 ? BusFrame.Status.TERMINAL_DWELL
                    : bus.dwellMs > 0 ? BusFrame.Status.STOPPED_AT_STOP : BusFrame.Status.MOVING;
            RouteLine.Position position = bus.line.positionAt(bus.distance);
            frame.latitude = position.latitude;
            frame.longitude = position.longitude;
            frame.bearingDegrees = position.bearing;
            frame.distanceAlongMeters = bus.distance;
            frame.speedKmh = frame.status == BusFrame.Status.MOVING ? SPEED_KMH : 0;
            frame.cruiseSpeedKmh = SPEED_KMH;
            if (frame.status != BusFrame.Status.MOVING) {
                frame.currentStopId = bus.line.stopId(bus.atStop);
                frame.currentStopSequenceNo = bus.line.stopSequence(bus.atStop);
            }
            if (frame.status != BusFrame.Status.TERMINAL_DWELL) {
                frame.nextStopId = bus.line.stopId(bus.nextStop);
                frame.nextStopSequenceNo = bus.line.stopSequence(bus.nextStop);
            }
            frame.dwellRemainingMs = bus.dwellMs;
            frame.terminalRemainingMs = bus.terminalMs;
            frame.tripSequence = bus.trip;
            frames.add(frame);
        }
        return frames;
    }
}
