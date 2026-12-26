package com.example.mdaproject.domain.seed;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Checks a seed before it is imported. Returns every problem found; an empty list means the
 * data is safe to import.
 */
public final class SeedValidator {

    // A box around greater Karachi, including Bahria Town and Gulshan-e-Hadeed.
    static final double MIN_LATITUDE = 24.74;
    static final double MAX_LATITUDE = 25.20;
    static final double MIN_LONGITUDE = 66.85;
    static final double MAX_LONGITUDE = 67.55;

    /** How far a stop may be from the line vertex it is anchored to (spec 7.4). */
    private static final double MAX_ANCHOR_GAP_METERS = 30;

    private final List<String> errors = new ArrayList<>();
    private final Map<String, SeedData.Stop> stops = new HashMap<>();

    private SeedValidator() {
    }

    public static List<String> validate(SeedData seed) {
        SeedValidator validator = new SeedValidator();
        validator.check(seed);
        return validator.errors;
    }

    private void check(SeedData seed) {
        if (seed == null || isEmpty(seed.routeDataVersion) || seed.categories == null
                || seed.stops == null || seed.routes == null || seed.buses == null) {
            errors.add("seed is missing a required section");
            return;
        }

        Set<String> categories = new HashSet<>();
        for (SeedData.Category category : seed.categories) {
            categories.add(category.serviceType);
        }

        for (SeedData.Stop stop : seed.stops) {
            if (isEmpty(stop.stopId) || isEmpty(stop.nameEn)) {
                errors.add("a stop has no id or name");
            }
            if (stops.put(stop.stopId, stop) != null) {
                errors.add("duplicate stop id " + stop.stopId);
            }
            checkInKarachi(stop.latitude, stop.longitude, "stop " + stop.stopId);
        }

        Map<String, SeedData.Route> routes = new HashMap<>();
        for (SeedData.Route route : seed.routes) {
            if (routes.put(route.routeId, route) != null) {
                errors.add("duplicate route id " + route.routeId);
            }
            if (route.services == null || route.services.isEmpty()
                    || !categories.containsAll(route.services)) {
                errors.add(route.routeId + ": missing or unknown service type");
            }
            checkDirections(route);
        }

        Set<String> busIds = new HashSet<>();
        for (SeedData.Bus bus : seed.buses) {
            if (!busIds.add(bus.busId)) {
                errors.add("duplicate bus id " + bus.busId);
            }
            SeedData.Route route = routes.get(bus.routeId);
            if (route == null || route.services == null || !route.services.contains(bus.serviceType)) {
                errors.add(bus.busId + ": route or service type does not exist");
            }
            if (!(bus.routeId + "_A").equals(bus.initialDirectionId)
                    && !(bus.routeId + "_B").equals(bus.initialDirectionId)) {
                errors.add(bus.busId + ": direction does not belong to its route");
            }
            if (bus.initialFraction < 0 || bus.initialFraction >= 1) {
                errors.add(bus.busId + ": initial fraction must be from 0 to below 1");
            }
        }
    }

    private void checkDirections(SeedData.Route route) {
        if (route.directions == null || route.directions.size() != 2
                || !(route.routeId + "_A").equals(route.directions.get(0).directionId)
                || !(route.routeId + "_B").equals(route.directions.get(1).directionId)) {
            errors.add(route.routeId + ": needs directions _A and _B");
            return;
        }
        boolean aUsable = checkDirection(route.directions.get(0));
        boolean bUsable = checkDirection(route.directions.get(1));
        if (aUsable && bUsable) {
            List<SeedData.Point> a = route.directions.get(0).points;
            List<SeedData.Point> b = route.directions.get(1).points;
            // A bus turns around on the spot, so the lines must meet exactly at both ends.
            if (!samePlace(a.get(a.size() - 1), b.get(0))
                    || !samePlace(b.get(b.size() - 1), a.get(0))) {
                errors.add(route.routeId + ": directions A and B do not connect at the terminals");
            }
        }
    }

    /** Returns false when the direction is too broken to compare its terminals. */
    private boolean checkDirection(SeedData.Direction direction) {
        String id = direction.directionId;
        List<SeedData.Point> points = direction.points;
        if (points == null || points.size() < 2) {
            errors.add(id + ": needs at least 2 points");
            return false;
        }
        for (int i = 0; i < points.size(); i++) {
            SeedData.Point point = points.get(i);
            if (point.sequence != i) {
                errors.add(id + ": point sequences must be unique and run 0, 1, 2...");
            }
            checkInKarachi(point.latitude, point.longitude, id + " point " + i);
            if (i > 0 && samePlace(points.get(i - 1), point)) {
                errors.add(id + ": point " + i + " repeats the previous point");
            }
        }

        List<SeedData.RouteStop> visits = direction.stops;
        if (visits == null || visits.size() < 2) {
            errors.add(id + ": needs at least 2 stops");
            return true;
        }
        int previousAnchor = -1;
        for (int i = 0; i < visits.size(); i++) {
            SeedData.RouteStop visit = visits.get(i);
            if (visit.sequence != i) {
                errors.add(id + ": stop sequences must be unique and run 0, 1, 2...");
            }
            SeedData.Stop stop = stops.get(visit.stopId);
            if (stop == null) {
                errors.add(id + ": unknown stop " + visit.stopId);
            }
            if (visit.pointSequence <= previousAnchor || visit.pointSequence >= points.size()) {
                errors.add(id + ": stop " + visit.stopId + " is anchored out of order");
                continue;
            }
            previousAnchor = visit.pointSequence;
            SeedData.Point anchor = points.get(visit.pointSequence);
            if (stop != null && GeoMath.distanceMeters(stop.latitude, stop.longitude,
                    anchor.latitude, anchor.longitude) > MAX_ANCHOR_GAP_METERS) {
                errors.add(id + ": stop " + visit.stopId + " is too far from the line");
            }
        }
        if (visits.get(0).pointSequence != 0
                || visits.get(visits.size() - 1).pointSequence != points.size() - 1) {
            errors.add(id + ": the line must start and end at a stop");
        }
        return true;
    }

    private void checkInKarachi(double latitude, double longitude, String what) {
        if (!(latitude >= MIN_LATITUDE && latitude <= MAX_LATITUDE
                && longitude >= MIN_LONGITUDE && longitude <= MAX_LONGITUDE)) {
            errors.add(what + ": coordinates are outside Karachi");
        }
    }

    private static boolean samePlace(SeedData.Point a, SeedData.Point b) {
        return a.latitude == b.latitude && a.longitude == b.longitude;
    }

    private static boolean isEmpty(String text) {
        return text == null || text.trim().isEmpty();
    }
}
