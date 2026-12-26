package com.example.mdaproject.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Upsert;

import com.example.mdaproject.data.local.entity.DataSetMeta;
import com.example.mdaproject.data.local.entity.FleetBusConfig;
import com.example.mdaproject.data.local.entity.Route;
import com.example.mdaproject.data.local.entity.RouteDirection;
import com.example.mdaproject.data.local.entity.RoutePoint;
import com.example.mdaproject.data.local.entity.RouteService;
import com.example.mdaproject.data.local.entity.RouteStop;
import com.example.mdaproject.data.local.entity.ServiceCategory;
import com.example.mdaproject.data.local.entity.Stop;
import com.example.mdaproject.data.local.entity.StaticData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Replaces the packaged route data in one transaction: either everything changes or nothing.
 * Favourites are kept, except those whose route or stop no longer exists.
 */
@Dao
public abstract class DataImportDao {

    @Transaction
    public void replaceStaticData(StaticData data) {
        // Remember per-bus settings so an update does not reset them.
        Map<String, FleetBusConfig> oldBuses = new HashMap<>();
        for (FleetBusConfig bus : getBuses()) {
            oldBuses.put(bus.busId, bus);
        }
        for (FleetBusConfig bus : data.buses) {
            FleetBusConfig old = oldBuses.get(bus.busId);
            if (old != null) {
                bus.enabled = old.enabled;
                bus.speedOverrideKmh = old.speedOverrideKmh;
            }
        }

        // Children first, because of the foreign keys.
        deleteBuses();
        deleteRouteStops();
        deleteRoutePoints();
        deleteDirections();
        deleteRouteServices();

        List<String> routeIds = new ArrayList<>();
        for (Route route : data.routes) {
            routeIds.add(route.routeId);
        }
        List<String> stopIds = new ArrayList<>();
        for (Stop stop : data.stops) {
            stopIds.add(stop.stopId);
        }
        deleteObsoleteFavouriteRoutes(routeIds);
        deleteObsoleteFavouriteStops(stopIds);
        deleteObsoleteRoutes(routeIds);
        deleteObsoleteStops(stopIds);

        // Upsert updates surviving rows in place, so favourites keep pointing at them.
        upsertCategories(data.categories);
        upsertRoutes(data.routes);
        upsertStops(data.stops);

        insertRouteServices(data.routeServices);
        deleteFavouritesOfRemovedServices();
        insertDirections(data.directions);
        insertRoutePoints(data.points);
        insertRouteStops(data.routeStops);
        insertBuses(data.buses);
        upsertMeta(data.meta);
    }

    @Query("SELECT * FROM fleet_bus_config")
    abstract List<FleetBusConfig> getBuses();

    @Query("DELETE FROM fleet_bus_config")
    abstract void deleteBuses();

    @Query("DELETE FROM route_stop")
    abstract void deleteRouteStops();

    @Query("DELETE FROM route_point")
    abstract void deleteRoutePoints();

    @Query("DELETE FROM route_direction")
    abstract void deleteDirections();

    @Query("DELETE FROM route_service")
    abstract void deleteRouteServices();

    @Query("DELETE FROM favourite_route WHERE routeId NOT IN (:keep)")
    abstract void deleteObsoleteFavouriteRoutes(List<String> keep);

    @Query("DELETE FROM favourite_route WHERE NOT EXISTS (SELECT 1 FROM route_service s "
            + "WHERE s.routeId = favourite_route.routeId "
            + "AND s.serviceType = favourite_route.serviceType)")
    abstract void deleteFavouritesOfRemovedServices();

    @Query("DELETE FROM favourite_stop WHERE stopId NOT IN (:keep)")
    abstract void deleteObsoleteFavouriteStops(List<String> keep);

    @Query("DELETE FROM route WHERE routeId NOT IN (:keep)")
    abstract void deleteObsoleteRoutes(List<String> keep);

    @Query("DELETE FROM stop WHERE stopId NOT IN (:keep)")
    abstract void deleteObsoleteStops(List<String> keep);

    @Upsert
    abstract void upsertCategories(List<ServiceCategory> rows);

    @Upsert
    abstract void upsertRoutes(List<Route> rows);

    @Upsert
    abstract void upsertStops(List<Stop> rows);

    @Upsert
    abstract void upsertMeta(DataSetMeta meta);

    @Insert
    abstract void insertRouteServices(List<RouteService> rows);

    @Insert
    abstract void insertDirections(List<RouteDirection> rows);

    @Insert
    abstract void insertRoutePoints(List<RoutePoint> rows);

    @Insert
    abstract void insertRouteStops(List<RouteStop> rows);

    @Insert
    abstract void insertBuses(List<FleetBusConfig> rows);
}
