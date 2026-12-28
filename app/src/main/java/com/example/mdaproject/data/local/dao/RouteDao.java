package com.example.mdaproject.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Query;

import com.example.mdaproject.data.local.entity.LinePoint;
import com.example.mdaproject.data.local.entity.RibbonStop;
import com.example.mdaproject.data.local.entity.Route;
import com.example.mdaproject.data.local.entity.RouteDirection;
import com.example.mdaproject.data.local.entity.RoutePoint;
import com.example.mdaproject.data.local.entity.RouteRow;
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

    /** Every route service with its terminals, counts and bookmark; updates by itself. */
    @Query("SELECT r.routeId, r.routeCode, rs.serviceType, "
            + "s1.nameEn AS fromName, s2.nameEn AS toName, "
            + "s1.nameUr AS fromNameUr, s2.nameUr AS toNameUr, "
            + "(SELECT COUNT(*) FROM route_stop st WHERE st.directionId = d.directionId) AS stopCount, "
            + "(SELECT COUNT(*) FROM fleet_bus_config b WHERE b.routeId = r.routeId "
            + "AND b.serviceType = rs.serviceType) AS busCount, "
            + "EXISTS(SELECT 1 FROM favourite_route f WHERE f.routeId = r.routeId "
            + "AND f.serviceType = rs.serviceType) AS saved "
            + "FROM route r "
            + "JOIN route_service rs ON rs.routeId = r.routeId "
            + "JOIN route_direction d ON d.routeId = r.routeId AND d.directionCode = 'A' "
            + "JOIN stop s1 ON s1.stopId = d.startStopId "
            + "JOIN stop s2 ON s2.stopId = d.endStopId")
    LiveData<List<RouteRow>> observeRouteRows();

    /** The points of every direction line, in drawing order. */
    @Query("SELECT d.routeId, p.directionId, p.latitude, p.longitude FROM route_point p "
            + "JOIN route_direction d ON d.directionId = p.directionId "
            + "ORDER BY p.directionId, p.pointSequence")
    LiveData<List<LinePoint>> observeLinePoints();

    @Query("SELECT s.stopId, s.nameEn, s.nameUr FROM route_stop st JOIN stop s ON s.stopId = st.stopId "
            + "WHERE st.directionId = :directionId ORDER BY st.sequenceNo")
    LiveData<List<RibbonStop>> observeRibbon(String directionId);
}
