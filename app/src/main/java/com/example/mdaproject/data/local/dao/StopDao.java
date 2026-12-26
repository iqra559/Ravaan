package com.example.mdaproject.data.local.dao;

import androidx.room.Dao;
import androidx.room.Query;

import com.example.mdaproject.data.local.entity.Stop;

import java.util.List;

/** Reads stops. Call from a background thread only. */
@Dao
public interface StopDao {

    @Query("SELECT * FROM stop ORDER BY nameEn")
    List<Stop> getStops();
}
