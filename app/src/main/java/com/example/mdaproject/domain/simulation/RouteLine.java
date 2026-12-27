package com.example.mdaproject.domain.simulation;

import com.example.mdaproject.domain.seed.GeoMath;

import java.util.List;

/** The geometry and stops of one direction of a route. Never changes after it is built. */
public final class RouteLine {

    /** A stop, given by the index of the line point it sits on. */
    public static final class Anchor {
        final String stopId;
        final int sequence;
        final int pointIndex;

        public Anchor(String stopId, int sequence, int pointIndex) {
            this.stopId = stopId;
            this.sequence = sequence;
            this.pointIndex = pointIndex;
        }
    }

    /** A place on the line and the compass direction of travel there. */
    static final class Position {
        final double latitude;
        final double longitude;
        final double bearing;

        private Position(double latitude, double longitude, double bearing) {
            this.latitude = latitude;
            this.longitude = longitude;
            this.bearing = bearing;
        }
    }

    public final String directionId;
    public final String routeId;
    private final double[] latitudes;
    private final double[] longitudes;
    /** Distance from the start of the line to each point. */
    private final double[] meters;
    private final List<Anchor> stops;

    /** The first stop must be on the first point and the last stop on the last point. */
    public RouteLine(String directionId, String routeId, double[] latitudes, double[] longitudes,
                     List<Anchor> stops) {
        if (latitudes.length < 2 || stops.size() < 2 || stops.get(0).pointIndex != 0
                || stops.get(stops.size() - 1).pointIndex != latitudes.length - 1) {
            throw new IllegalArgumentException("Line must start and end at a stop: " + directionId);
        }
        this.directionId = directionId;
        this.routeId = routeId;
        this.latitudes = latitudes;
        this.longitudes = longitudes;
        this.stops = stops;
        meters = new double[latitudes.length];
        for (int i = 1; i < latitudes.length; i++) {
            meters[i] = meters[i - 1] + GeoMath.distanceMeters(
                    latitudes[i - 1], longitudes[i - 1], latitudes[i], longitudes[i]);
        }
    }

    double length() {
        return meters[meters.length - 1];
    }

    public int stopCount() {
        return stops.size();
    }

    public String stopId(int index) {
        return stops.get(index).stopId;
    }

    public int stopSequence(int index) {
        return stops.get(index).sequence;
    }

    public double stopMeters(int index) {
        return meters[stops.get(index).pointIndex];
    }

    Position positionAt(double distance) {
        int i = 0;
        while (i < meters.length - 2 && distance >= meters[i + 1]) {
            i++;
        }
        double segment = meters[i + 1] - meters[i];
        double part = segment <= 0 ? 0 : Math.max(0, Math.min(1, (distance - meters[i]) / segment));
        double latitude = latitudes[i] + (latitudes[i + 1] - latitudes[i]) * part;
        double longitude = longitudes[i] + (longitudes[i + 1] - longitudes[i]) * part;
        double east = (longitudes[i + 1] - longitudes[i]) * Math.cos(Math.toRadians(latitudes[i]));
        double north = latitudes[i + 1] - latitudes[i];
        double bearing = (Math.toDegrees(Math.atan2(east, north)) + 360) % 360;
        return new Position(latitude, longitude, bearing);
    }
}
