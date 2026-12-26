package com.example.mdaproject.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.PrimaryKey;

/** A saved route. Written by the user, never by the data import (except removal). */
@Entity(tableName = "favourite_route",
        foreignKeys = @ForeignKey(entity = Route.class, parentColumns = "routeId",
                childColumns = "routeId"))
public class FavouriteRoute {

    @PrimaryKey
    @NonNull
    public String routeId = "";
    /** Epoch milliseconds. */
    public long createdAt;
}
