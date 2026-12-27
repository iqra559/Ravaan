package com.example.mdaproject.data.repository;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.mdaproject.data.local.AppDatabase;
import com.example.mdaproject.data.local.entity.FavouriteRoute;
import com.example.mdaproject.data.local.entity.FavouriteStop;
import com.example.mdaproject.data.local.entity.LinePoint;
import com.example.mdaproject.data.local.entity.MapStop;
import com.example.mdaproject.data.local.entity.StopRow;
import com.example.mdaproject.data.local.entity.RibbonStop;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.domain.RouteOrder;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/** What the screens use to read routes and change bookmarks. */
public class RouteRepository {

    private final AppDatabase database;
    private final Executor io;

    public RouteRepository(AppDatabase database, Executor io) {
        this.database = database;
        this.io = io;
    }

    /** Route services ordered by service (Red, Pink, EV) and then route number. */
    public LiveData<List<RouteRow>> observeRouteRows() {
        return Transformations.map(database.routeDao().observeRouteRows(), rows -> {
            List<RouteRow> sorted = new ArrayList<>(rows);
            sorted.sort(RouteOrder::compare);
            return sorted;
        });
    }

    public LiveData<List<RibbonStop>> observeRibbon(String directionId) {
        return database.routeDao().observeRibbon(directionId);
    }

    public LiveData<List<StopRow>> observeStopRows() {
        return database.stopDao().observeStopRows();
    }

    public LiveData<List<String>> observeRouteIdsAt(String stopId) {
        return database.stopDao().observeRouteIds(stopId);
    }

    public LiveData<List<LinePoint>> observeLinePoints() {
        return database.routeDao().observeLinePoints();
    }

    public LiveData<List<MapStop>> observeMapStops() {
        return database.stopDao().observeMapStops();
    }

    public void toggleSaved(StopRow row) {
        boolean wasSaved = row.saved;
        String stopId = row.stopId;
        io.execute(() -> {
            if (wasSaved) {
                database.favouriteDao().removeStop(stopId);
            } else {
                FavouriteStop favourite = new FavouriteStop();
                favourite.stopId = stopId;
                favourite.createdAt = System.currentTimeMillis();
                database.favouriteDao().addStop(favourite);
            }
        });
    }

    /** Flips the bookmark. The list updates by itself through LiveData. */
    public void toggleSaved(RouteRow row) {
        boolean wasSaved = row.saved;
        String routeId = row.routeId;
        String serviceType = row.serviceType;
        io.execute(() -> {
            if (wasSaved) {
                database.favouriteDao().removeRoute(routeId, serviceType);
            } else {
                FavouriteRoute favourite = new FavouriteRoute();
                favourite.routeId = routeId;
                favourite.serviceType = serviceType;
                favourite.createdAt = System.currentTimeMillis();
                database.favouriteDao().addRoute(favourite);
            }
        });
    }
}
