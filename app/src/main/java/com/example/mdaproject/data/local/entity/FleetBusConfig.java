package com.example.mdaproject.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** Settings of one simulated bus. */
@Entity(tableName = "fleet_bus_config",
        foreignKeys = {
                @ForeignKey(entity = Route.class, parentColumns = "routeId", childColumns = "routeId"),
                @ForeignKey(entity = RouteDirection.class, parentColumns = "directionId",
                        childColumns = "initialDirectionId")},
        indices = {@Index("routeId"), @Index("initialDirectionId")})
public class FleetBusConfig {

    @PrimaryKey
    @NonNull
    public String busId = "";
    @NonNull
    public String routeId = "";
    @NonNull
    public String serviceType = "";
    @NonNull
    public String initialDirectionId = "";
    /** Start position as a fraction of the line length. */
    public double initialFraction;
    public boolean enabled = true;
    public Double speedOverrideKmh;
}
