package com.example.mdaproject.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** One way along a route: {routeId}_A or {routeId}_B. */
@Entity(tableName = "route_direction",
        foreignKeys = {
                @ForeignKey(entity = Route.class, parentColumns = "routeId", childColumns = "routeId"),
                @ForeignKey(entity = Stop.class, parentColumns = "stopId", childColumns = "startStopId"),
                @ForeignKey(entity = Stop.class, parentColumns = "stopId", childColumns = "endStopId")},
        indices = {@Index(value = {"routeId", "directionCode"}, unique = true),
                @Index("startStopId"), @Index("endStopId")})
public class RouteDirection {

    @PrimaryKey
    @NonNull
    public String directionId = "";
    @NonNull
    public String routeId = "";
    @NonNull
    public String directionCode = "";
    @NonNull
    public String startStopId = "";
    @NonNull
    public String endStopId = "";
    public double totalDistanceMeters;
}
