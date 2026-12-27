package com.example.mdaproject.data.local.entity;

/** A stop with its position. A query result, not a table. */
public class MapStop {
    public String stopId;
    public String nameEn;
    public String nameUr;
    public double latitude;
    public double longitude;
    /** Comma separated, for example "R1,R9". */
    public String routeIds;
}
