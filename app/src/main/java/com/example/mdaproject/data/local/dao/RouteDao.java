package com.example.mdaproject.data.local.dao;

import androidx.room.Dao;
import androidx.room.Query;

import com.example.mdaproject.data.local.entity.Route;
import com.example.mdaproject.data.local.entity.RouteDirection;
import com.example.mdaproject.data.local.entity.RoutePoint;
import com.example.mdaproject.data.local.entity.RouteService;
import com.example.mdaproject.data.local.entity.RouteStop;

import java.util.List;

/** Reads routes and their geometry. Call from a background thread only. */
@Dao
public interface RouteDao {

    @Query("SELECT * FROM route ORDER BY routeCode")
    List<Route> getRoutes();

    @Query("SELECT * FROM route_service WHERE routeId = :routeId")
    List<RouteService> getServices(String routeId);

    @Query("SELECT * FROM route_direction WHERE routeId = :routeId ORDER BY directionCode")
    List<RouteDirection> getDirections(String routeId);

    @Query("SELECT * FROM route_point WHERE directionId = :directionId ORDER BY pointSequence")
    List<RoutePoint> getPoints(String directionId);

    @Query("SELECT * FROM route_stop WHERE directionId = :directionId ORDER BY sequenceNo")
    List<RouteStop> getRouteStops(String directionId);
}
