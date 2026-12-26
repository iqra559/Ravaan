package com.example.mdaproject.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.PrimaryKey;

/** A saved stop. Written by the user, never by the data import (except removal). */
@Entity(tableName = "favourite_stop",
        foreignKeys = @ForeignKey(entity = Stop.class, parentColumns = "stopId",
                childColumns = "stopId"))
public class FavouriteStop {

    @PrimaryKey
    @NonNull
    public String stopId = "";
    /** Epoch milliseconds. */
    public long createdAt;
}
