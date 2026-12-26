package com.example.mdaproject.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;

/** One vertex of a direction line. */
@Entity(tableName = "route_point",
        primaryKeys = {"directionId", "pointSequence"},
        foreignKeys = @ForeignKey(entity = RouteDirection.class, parentColumns = "directionId",
                childColumns = "directionId"))
public class RoutePoint {

    @NonNull
    public String directionId = "";
    public int pointSequence;
    public double latitude;
    public double longitude;
    /** STOP_ANCHOR, WAYPOINT or TERMINAL_ANCHOR. */
    @NonNull
    public String pointType = "";
    /** Distance along the line from its start. */
    public double cumulativeMeters;
}
