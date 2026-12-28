package com.example.mdaproject.data.repository;

import com.example.mdaproject.domain.simulation.RouteLine;
import com.example.mdaproject.domain.tracking.Eta;
import com.example.mdaproject.domain.tracking.LiveBus;
import com.example.mdaproject.domain.tracking.LiveState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Everything the passenger screens need about the live fleet at one moment. */
public final class LiveSnapshot {

    /** One bus coming to a stop. */
    public static final class Arrival {
        public final LiveBus bus;
        public final Eta eta;
        public final RouteLine line;

        private Arrival(LiveBus bus, Eta eta, RouteLine line) {
            this.bus = bus;
            this.eta = eta;
            this.line = line;
        }
    }

    public final LiveState state;
    /** Seconds since the last update from the simulator. */
    public final long ageSeconds;
    /** When not RUNNING these are the last known positions, to be shown greyed. */
    public final List<LiveBus> buses;
    private final Map<String, RouteLine> lines;
    private final Map<String, String> stopNames;

    private final Map<String, String> urduNames;

    LiveSnapshot(LiveState state, long ageSeconds, List<LiveBus> buses,
                 Map<String, RouteLine> lines, Map<String, String> stopNames,
                 Map<String, String> urduNames) {
        this.urduNames = urduNames;
        this.state = state;
        this.ageSeconds = ageSeconds;
        this.buses = buses;
        this.lines = lines;
        this.stopNames = stopNames;
    }

    /** Arrival times are only given while the simulator is running and up to date. */
    public boolean isRunning() {
        return state == LiveState.RUNNING;
    }

    public RouteLine line(String directionId) {
        return lines.get(directionId);
    }

    /** The Urdu name if asked for and known, else the English one. */
    public String stopName(String stopId, boolean urdu) {
        String name = urdu ? urduNames.get(stopId) : null;
        return name != null ? name : stopNames.getOrDefault(stopId, "");
    }

    /** The name of the last stop of a direction. */
    public String destination(String directionId, boolean urdu) {
        RouteLine line = lines.get(directionId);
        return line == null ? "" : stopName(line.stopId(line.stopCount() - 1), urdu);
    }

    public LiveBus bus(String busId) {
        for (LiveBus bus : buses) {
            if (bus.busId.equals(busId)) {
                return bus;
            }
        }
        return null;
    }

    /** Buses coming to a stop, soonest first. */
    public List<Arrival> arrivalsAt(String stopId) {
        List<Arrival> arrivals = new ArrayList<>();
        if (!isRunning()) {
            return arrivals;
        }
        for (LiveBus bus : buses) {
            RouteLine line = lines.get(bus.directionId);
            if (line == null) {
                continue;
            }
            for (int i = 0; i < line.stopCount(); i++) {
                if (line.stopId(i).equals(stopId)) {
                    Eta eta = Eta.to(bus, line, i);
                    if (eta != null) {
                        arrivals.add(new Arrival(bus, eta, line));
                        break;
                    }
                }
            }
        }
        Collections.sort(arrivals, Comparator.<Arrival>comparingLong(a -> a.eta.seconds)
                .thenComparing(a -> a.bus.busId));
        return arrivals;
    }
}
