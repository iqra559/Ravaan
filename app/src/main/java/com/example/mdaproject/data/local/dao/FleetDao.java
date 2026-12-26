package com.example.mdaproject.data.local.dao;

import androidx.room.Dao;
import androidx.room.Query;

import com.example.mdaproject.data.local.entity.FleetBusConfig;

import java.util.List;

/** Reads the simulated bus list. Call from a background thread only. */
@Dao
public interface FleetDao {

    @Query("SELECT * FROM fleet_bus_config ORDER BY busId")
    List<FleetBusConfig> getBuses();
}
