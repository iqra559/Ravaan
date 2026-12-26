package com.example.mdaproject.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.mdaproject.data.local.entity.FavouriteRoute;
import com.example.mdaproject.data.local.entity.FavouriteStop;

import java.util.List;

/** Saved routes and stops. Adding twice is harmless. Call from a background thread only. */
@Dao
public interface FavouriteDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void addRoute(FavouriteRoute favourite);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void addStop(FavouriteStop favourite);

    @Query("DELETE FROM favourite_route WHERE routeId = :routeId AND serviceType = :serviceType")
    void removeRoute(String routeId, String serviceType);

    @Query("DELETE FROM favourite_stop WHERE stopId = :stopId")
    void removeStop(String stopId);

    @Query("SELECT * FROM favourite_route ORDER BY createdAt")
    List<FavouriteRoute> getRoutes();

    @Query("SELECT * FROM favourite_stop ORDER BY createdAt")
    List<FavouriteStop> getStops();
}
