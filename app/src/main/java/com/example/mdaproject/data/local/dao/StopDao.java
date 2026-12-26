package com.example.mdaproject.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Query;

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

    /** Ids of the routes that pass this stop in either direction. */
    @Query("SELECT DISTINCT d.routeId FROM route_stop st "
            + "JOIN route_direction d ON d.directionId = st.directionId WHERE st.stopId = :stopId")
    LiveData<List<String>> observeRouteIds(String stopId);
}
