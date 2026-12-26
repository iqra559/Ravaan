package com.example.mdaproject.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** One physical route line. Its service types are in {@link RouteService}. */
@Entity(tableName = "route", indices = {@Index(value = "routeCode", unique = true)})
public class Route {

    @PrimaryKey
    @NonNull
    public String routeId = "";
    @NonNull
    public String routeCode = "";
    @NonNull
    public String nameEn = "";
    public String nameUr;
    /** PROVISIONAL until the group has verified the coordinates. */
    @NonNull
    public String routeStatus = "";
}
