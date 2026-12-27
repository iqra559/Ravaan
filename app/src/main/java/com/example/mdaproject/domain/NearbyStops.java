package com.example.mdaproject.domain;

import com.example.mdaproject.domain.seed.GeoMath;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Finds the stops close to a position. Straight-line distance, not walking distance. */
public final class NearbyStops {

    public static final int NEARBY_STOPS_RADIUS_METERS = 2000;

    /** A place that can be near the passenger. */
    public static final class Place {
        final String stopId;
        final String name;
        final double latitude;
        final double longitude;

        public Place(String stopId, String name, double latitude, double longitude) {
            this.stopId = stopId;
            this.name = name;
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    public static final class Result {
        public final String stopId;
        public final String name;
        public final double meters;

        Result(String stopId, String name, double meters) {
            this.stopId = stopId;
            this.name = name;
            this.meters = meters;
        }
    }

    private NearbyStops() {
    }

    /** Stops within the radius, nearest first; equal distances are ordered by stop id. */
    public static List<Result> find(List<Place> places, double latitude, double longitude) {
        List<Result> found = new ArrayList<>();
        for (Place place : places) {
            double meters = GeoMath.distanceMeters(latitude, longitude,
                    place.latitude, place.longitude);
            if (meters <= NEARBY_STOPS_RADIUS_METERS) {
                found.add(new Result(place.stopId, place.name, meters));
            }
        }
        found.sort(Comparator.<Result>comparingDouble(r -> r.meters).thenComparing(r -> r.stopId));
        return found;
    }
}
