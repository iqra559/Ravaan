package com.example.mdaproject.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;

/** Which services run on a route (R1 and R9 have both RED and PINK). */
@Entity(tableName = "route_service",
        primaryKeys = {"routeId", "serviceType"},
        foreignKeys = {
                @ForeignKey(entity = Route.class, parentColumns = "routeId", childColumns = "routeId"),
                @ForeignKey(entity = ServiceCategory.class, parentColumns = "serviceType",
                        childColumns = "serviceType")},
        indices = {@Index("serviceType")})
public class RouteService {

    @NonNull
    public String routeId = "";
    @NonNull
    public String serviceType = "";
}
