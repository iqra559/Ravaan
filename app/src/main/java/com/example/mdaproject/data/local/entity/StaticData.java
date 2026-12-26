package com.example.mdaproject.data.local.entity;

import java.util.ArrayList;
import java.util.List;

/** All rows of one data package, ready to be written. Not a table. */
public class StaticData {
    public DataSetMeta meta;
    public final List<ServiceCategory> categories = new ArrayList<>();
    public final List<Route> routes = new ArrayList<>();
    public final List<RouteService> routeServices = new ArrayList<>();
    public final List<Stop> stops = new ArrayList<>();
    public final List<RouteDirection> directions = new ArrayList<>();
    public final List<RoutePoint> points = new ArrayList<>();
    public final List<RouteStop> routeStops = new ArrayList<>();
    public final List<FleetBusConfig> buses = new ArrayList<>();
}
