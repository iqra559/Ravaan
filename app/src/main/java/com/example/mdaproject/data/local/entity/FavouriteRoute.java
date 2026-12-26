package com.example.mdaproject.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;

/**
 * A saved route service, so R1 Red and R1 Pink are bookmarked separately.
 * Written by the user, never by the data import (except removal).
 */
@Entity(tableName = "favourite_route",
        primaryKeys = {"routeId", "serviceType"},
        foreignKeys = @ForeignKey(entity = Route.class, parentColumns = "routeId",
                childColumns = "routeId"))
public class FavouriteRoute {

    @NonNull
    public String routeId = "";
    @NonNull
    public String serviceType = "";
    /** Epoch milliseconds. */
    public long createdAt;
}
