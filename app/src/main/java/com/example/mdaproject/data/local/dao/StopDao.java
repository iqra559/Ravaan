package com.example.mdaproject.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Query;

import com.example.mdaproject.data.local.entity.MapStop;
import com.example.mdaproject.data.local.entity.Stop;
import com.example.mdaproject.data.local.entity.StopRow;

import java.util.List;

/** Reads stops. {@link #getStops()} must be called from a background thread. */
@Dao
public interface StopDao {

    @Query("SELECT * FROM stop ORDER BY nameEn")
    List<Stop> getStops();

    @Query("SELECT s.stopId, s.nameEn, s.nameUr, "
            + "EXISTS(SELECT 1 FROM favourite_stop f WHERE f.stopId = s.stopId) AS saved "
            + "FROM stop s ORDER BY s.nameEn")
    LiveData<List<StopRow>> observeStopRows();

    /** Stops with their position and the routes through them, for the map and nearby stops. */
    @Query("SELECT s.stopId, s.nameEn, s.nameUr, s.latitude, s.longitude, "
            + "GROUP_CONCAT(DISTINCT d.routeId) AS routeIds "
            + "FROM stop s JOIN route_stop st ON st.stopId = s.stopId "
            + "JOIN route_direction d ON d.directionId = st.directionId "
            + "GROUP BY s.stopId, s.nameEn, s.nameUr, s.latitude, s.longitude")
    LiveData<List<MapStop>> observeMapStops();

    /** Ids of the routes that pass this stop in either direction. */
    @Query("SELECT DISTINCT d.routeId FROM route_stop st "
            + "JOIN route_direction d ON d.directionId = st.directionId WHERE st.stopId = :stopId")
    LiveData<List<String>> observeRouteIds(String stopId);
}
