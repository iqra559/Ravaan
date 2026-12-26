package com.example.mdaproject.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** RED, PINK or EV. */
@Entity(tableName = "service_category")
public class ServiceCategory {

    @PrimaryKey
    @NonNull
    public String serviceType = "";
    @NonNull
    public String nameEn = "";
    @NonNull
    public String nameUr = "";
    /** Name of a theme colour, so light and dark mode can differ. */
    @NonNull
    public String colorToken = "";
}
