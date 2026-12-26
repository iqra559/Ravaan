package com.example.mdaproject.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** A physical stop, shared by all routes that use it. */
@Entity(tableName = "stop")
public class Stop {

    @PrimaryKey
    @NonNull
    public String stopId = "";
    @NonNull
    public String nameEn = "";
    public String nameUr;
    public double latitude;
    public double longitude;
    public String sourceRef;
    /** UNVERIFIED or REVIEWED. */
    @NonNull
    public String verificationStatus = "";
}
