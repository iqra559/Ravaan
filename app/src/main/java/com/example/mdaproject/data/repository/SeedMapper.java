package com.example.mdaproject.data.repository;

import com.example.mdaproject.data.local.entity.DataSetMeta;
import com.example.mdaproject.data.local.entity.FleetBusConfig;
import com.example.mdaproject.data.local.entity.Route;
import com.example.mdaproject.data.local.entity.RouteDirection;
import com.example.mdaproject.data.local.entity.RoutePoint;
import com.example.mdaproject.data.local.entity.RouteService;
import com.example.mdaproject.data.local.entity.RouteStop;
import com.example.mdaproject.data.local.entity.ServiceCategory;
import com.example.mdaproject.data.local.entity.StaticData;
import com.example.mdaproject.data.local.entity.Stop;
import com.example.mdaproject.domain.seed.GeoMath;
import com.example.mdaproject.domain.seed.SeedData;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Turns a validated seed into database rows and works out the distances along each line. */
final class SeedMapper {

    private SeedMapper() {
    }

    static StaticData toStaticData(SeedData seed, long now) {
        StaticData data = new StaticData();
        data.meta = new DataSetMeta(DataSetMeta.SINGLETON_ID, seed.routeDataVersion, now,
                seed.sourceNotes);

        for (SeedData.Category c : seed.categories) {
            ServiceCategory row = new ServiceCategory();
            row.serviceType = c.serviceType;
            row.nameEn = c.nameEn;
            row.nameUr = c.nameUr;
            row.colorToken = "service_" + c.serviceType.toLowerCase(Locale.ROOT);
            data.categories.add(row);
        }

        Map<String, SeedData.Stop> stops = new HashMap<>();
        for (SeedData.Stop s : seed.stops) {
            stops.put(s.stopId, s);
            Stop row = new Stop();
            row.stopId = s.stopId;
            row.nameEn = s.nameEn;
            row.nameUr = s.nameUr;
            row.latitude = s.latitude;
            row.longitude = s.longitude;
            row.sourceRef = s.source;
            row.verificationStatus = "UNVERIFIED";
            data.stops.add(row);
        }

        for (SeedData.Route r : seed.routes) {
            data.routes.add(route(r, stops));
            for (String serviceType : r.services) {
                RouteService row = new RouteService();
                row.routeId = r.routeId;
                row.serviceType = serviceType;
                data.routeServices.add(row);
            }
            for (SeedData.Direction d : r.directions) {
                addDirection(data, r.routeId, d);
            }
        }

        for (SeedData.Bus b : seed.buses) {
            FleetBusConfig row = new FleetBusConfig();
            row.busId = b.busId;
            row.routeId = b.routeId;
            row.serviceType = b.serviceType;
            row.initialDirectionId = b.initialDirectionId;
            row.initialFraction = b.initialFraction;
            data.buses.add(row);
        }
        return data;
    }

    /** The route is named after the two ends of direction A. */
    private static Route route(SeedData.Route r, Map<String, SeedData.Stop> stops) {
        SeedData.Direction a = r.directions.get(0);
        SeedData.Stop first = stops.get(a.stops.get(0).stopId);
        SeedData.Stop last = stops.get(a.stops.get(a.stops.size() - 1).stopId);
        Route row = new Route();
        row.routeId = r.routeId;
        row.routeCode = r.routeId;
        row.nameEn = first.nameEn + " – " + last.nameEn;
        row.nameUr = first.nameUr + " – " + last.nameUr;
        row.routeStatus = "PROVISIONAL";
        return row;
    }

    private static void addDirection(StaticData data, String routeId, SeedData.Direction d) {
        double meters = 0;
        for (int i = 0; i < d.points.size(); i++) {
            SeedData.Point p = d.points.get(i);
            if (i > 0) {
                SeedData.Point previous = d.points.get(i - 1);
                meters += GeoMath.distanceMeters(previous.latitude, previous.longitude,
                        p.latitude, p.longitude);
            }
            RoutePoint row = new RoutePoint();
            row.directionId = d.directionId;
            row.pointSequence = p.sequence;
            row.latitude = p.latitude;
            row.longitude = p.longitude;
            boolean terminal = i == 0 || i == d.points.size() - 1;
            row.pointType = terminal ? "TERMINAL_ANCHOR"
                    : p.type.equals("STOP") ? "STOP_ANCHOR" : "WAYPOINT";
            row.cumulativeMeters = meters;
            data.points.add(row);
        }

        for (SeedData.RouteStop s : d.stops) {
            RouteStop row = new RouteStop();
            row.directionId = d.directionId;
            row.sequenceNo = s.sequence;
            row.stopId = s.stopId;
            row.anchorPointSequence = s.pointSequence;
            row.isKeyStop = true;
            data.routeStops.add(row);
        }

        RouteDirection row = new RouteDirection();
        row.directionId = d.directionId;
        row.routeId = routeId;
        row.directionCode = d.code;
        row.startStopId = d.stops.get(0).stopId;
        row.endStopId = d.stops.get(d.stops.size() - 1).stopId;
        row.totalDistanceMeters = meters;
        data.directions.add(row);
    }
}
