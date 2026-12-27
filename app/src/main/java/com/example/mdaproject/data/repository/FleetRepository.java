package com.example.mdaproject.data.repository;

import com.example.mdaproject.data.local.AppDatabase;
import com.example.mdaproject.data.local.entity.DataSetMeta;
import com.example.mdaproject.data.local.entity.FleetBusConfig;
import com.example.mdaproject.data.local.entity.Route;
import com.example.mdaproject.data.local.entity.RouteDirection;
import com.example.mdaproject.data.local.entity.RoutePoint;
import com.example.mdaproject.data.local.entity.RouteStop;
import com.example.mdaproject.domain.simulation.BusStart;
import com.example.mdaproject.domain.simulation.RouteLine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Reads what the simulator needs from Room. Call from a background thread only. */
public class FleetRepository {

    public static final class Fleet {
        public final List<RouteLine> lines = new ArrayList<>();
        public final List<BusStart> buses = new ArrayList<>();
        public final List<String> routeIds = new ArrayList<>();
        /** routeId and serviceType of every bus service, in list order. */
        public final List<String[]> services = new ArrayList<>();
        private final Map<String, Integer> busCounts = new HashMap<>();
        public String routeDataVersion;

        public int busCount(String routeId, String serviceType) {
            return busCounts.getOrDefault(routeId + serviceType, 0);
        }
    }

    private final AppDatabase database;

    public FleetRepository(AppDatabase database) {
        this.database = database;
    }

    /** Returns null while the packaged route data has not been imported yet. */
    public Fleet load() {
        DataSetMeta meta = database.dataSetMetaDao().get();
        if (meta == null) {
            return null;
        }
        Fleet fleet = new Fleet();
        fleet.routeDataVersion = meta.routeDataVersion;
        for (Route route : database.routeDao().getRoutes()) {
            fleet.routeIds.add(route.routeId);
            for (RouteDirection direction : database.routeDao().getDirections(route.routeId)) {
                fleet.lines.add(line(direction));
            }
        }
        for (FleetBusConfig bus : database.fleetDao().getBuses()) {
            fleet.buses.add(new BusStart(bus.busId, bus.serviceType, bus.initialDirectionId,
                    bus.initialFraction));
            if (fleet.busCounts.merge(bus.routeId + bus.serviceType, 1, Integer::sum) == 1) {
                fleet.services.add(new String[]{bus.routeId, bus.serviceType});
            }
        }
        return fleet;
    }

    private RouteLine line(RouteDirection direction) {
        List<RoutePoint> points = database.routeDao().getPoints(direction.directionId);
        double[] latitudes = new double[points.size()];
        double[] longitudes = new double[points.size()];
        Map<Integer, Integer> indexOfSequence = new HashMap<>();
        for (int i = 0; i < points.size(); i++) {
            latitudes[i] = points.get(i).latitude;
            longitudes[i] = points.get(i).longitude;
            indexOfSequence.put(points.get(i).pointSequence, i);
        }
        List<RouteLine.Anchor> anchors = new ArrayList<>();
        for (RouteStop stop : database.routeDao().getRouteStops(direction.directionId)) {
            anchors.add(new RouteLine.Anchor(stop.stopId, stop.sequenceNo,
                    indexOfSequence.get(stop.anchorPointSequence)));
        }
        return new RouteLine(direction.directionId, direction.routeId, latitudes, longitudes,
                anchors);
    }
}
