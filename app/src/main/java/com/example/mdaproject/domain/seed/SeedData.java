package com.example.mdaproject.domain.seed;

import java.util.List;

/** Java shape of assets/route_seed.json. Gson fills these fields. */
public class SeedData {

    public String routeDataVersion;
    public String sourceNotes;
    public List<Category> categories;
    public List<Stop> stops;
    public List<Route> routes;
    public List<Bus> buses;

    public static class Category {
        public String serviceType;
        public String nameEn;
        public String nameUr;
    }

    public static class Stop {
        public String stopId;
        public String nameEn;
        public String nameUr;
        public double latitude;
        public double longitude;
        public String source;
    }

    public static class Route {
        public String routeId;
        public List<String> services;
        public List<Direction> directions;
    }

    public static class Direction {
        public String directionId;
        public String code;
        public List<Point> points;
        public List<RouteStop> stops;
    }

    /** One vertex of the route line: a stop or a road bend. */
    public static class Point {
        public int sequence;
        public String type;
        public double latitude;
        public double longitude;
    }

    /** A stop visited by a direction, anchored to one vertex of its line. */
    public static class RouteStop {
        public int sequence;
        public String stopId;
        public int pointSequence;
    }

    public static class Bus {
        public String busId;
        public String routeId;
        public String serviceType;
        public String initialDirectionId;
        public double initialFraction;
    }
}
