package com.example.mdaproject.data.local.entity;

/** One service of one route, as shown in lists. A query result, not a table. */
public class RouteRow {
    public String routeId;
    public String routeCode;
    public String serviceType;
    /** Terminals of direction A. */
    public String fromName;
    public String toName;
    public String fromNameUr;
    public String toNameUr;
    public int stopCount;
    public int busCount;
    public boolean saved;
}
