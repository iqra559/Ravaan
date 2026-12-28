package com.example.mdaproject.presentation.passenger;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mdaproject.RavaanApp;
import com.example.mdaproject.platform.LanguagePreference;
import com.example.mdaproject.data.local.entity.LinePoint;
import com.example.mdaproject.data.local.entity.MapStop;
import com.example.mdaproject.data.local.entity.RouteRow;
import com.example.mdaproject.data.repository.RouteRepository;
import com.example.mdaproject.domain.ServiceType;

import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.LineString;
import org.maplibre.geojson.Point;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.concurrent.Executor;

/**
 * What the map shows. Scoped to the activity so other screens can ask for a route or a stop before
 * opening the Map tab, and so the camera stays where it was.
 */
public class MapViewModel extends AndroidViewModel {

    /** What the passenger asked to see. A new object each time, so the camera moves again. */
    static final class Selection {
        /** null means all services. */
        final ServiceType service;
        /** null means all routes. */
        final String routeId;
        /** A stop to zoom to, or null. */
        final String stopId;

        Selection(ServiceType service, String routeId, String stopId) {
            this.service = service;
            this.routeId = routeId;
            this.stopId = stopId;
        }
    }

    /** The GeoJSON for one selection. */
    static final class Layers {
        Selection selection;
        FeatureCollection lines;
        FeatureCollection stops;
        /** Every visible line point, used to fit the camera. */
        final List<LatLng> extent = new ArrayList<>();
        LatLng focusStop;
    }

    private final Executor io;
    private final MutableLiveData<Selection> selection =
            new MutableLiveData<>(new Selection(null, null, null));
    private final MediatorLiveData<Layers> layers = new MediatorLiveData<>();
    private final LiveData<List<RouteRow>> rows;
    private final LiveData<List<LinePoint>> points;
    private final LiveData<List<MapStop>> stops;

    /** The stop shown in the bottom sheet, or null when the sheet is closed. */
    String sheetStopId;
    /** The bus shown in the bottom sheet, or null. */
    String sheetBusId;
    /** The selection the camera has already moved to. */
    Selection fitted;
    /** Where the camera was when the map was last closed. */
    CameraPosition camera;

    /** Set by the map screen, because the language can change while this object lives on. */
    private boolean urdu;

    public MapViewModel(@NonNull Application application) {
        super(application);
        RavaanApp app = (RavaanApp) application;
        io = app.getContainer().getIoExecutor();
        RouteRepository repository = app.getContainer().getRouteRepository();
        rows = repository.observeRouteRows();
        points = repository.observeLinePoints();
        stops = repository.observeMapStops();
        layers.addSource(selection, value -> rebuild());
        layers.addSource(rows, value -> rebuild());
        layers.addSource(points, value -> rebuild());
        layers.addSource(stops, value -> rebuild());
    }

    void setUrdu(boolean value) {
        if (urdu != value) {
            urdu = value;
            rebuild();
        }
    }

    LiveData<Selection> getSelection() {
        return selection;
    }

    LiveData<Layers> getLayers() {
        return layers;
    }

    /** Closes whichever bottom sheet is open. */
    void clearSheet() {
        sheetStopId = null;
        sheetBusId = null;
    }

    @Nullable
    MapStop findStop(@Nullable String stopId) {
        List<MapStop> all = stops.getValue();
        if (stopId != null && all != null) {
            for (MapStop stop : all) {
                if (stop.stopId.equals(stopId)) {
                    return stop;
                }
            }
        }
        return null;
    }

    /** Every route service through a stop, whatever the map filter is. */
    List<RouteRow> routesAt(MapStop stop) {
        List<RouteRow> here = new ArrayList<>();
        List<RouteRow> all = rows.getValue();
        if (all != null) {
            List<String> ids = Arrays.asList(stop.routeIds.split(","));
            for (RouteRow row : all) {
                if (ids.contains(row.routeId)) {
                    here.add(row);
                }
            }
        }
        return here;
    }

    void showService(@Nullable ServiceType service) {
        clearSheet();
        selection.setValue(new Selection(service, null, null));
    }

    void showRoute(String routeId, ServiceType service) {
        clearSheet();
        selection.setValue(new Selection(service, routeId, null));
    }

    void showStop(String stopId) {
        clearSheet();
        sheetStopId = stopId;
        selection.setValue(new Selection(null, null, stopId));
    }

    private void rebuild() {
        Selection current = selection.getValue();
        List<RouteRow> allRows = rows.getValue();
        List<LinePoint> allPoints = points.getValue();
        List<MapStop> allStops = stops.getValue();
        if (current == null || allRows == null || allPoints == null || allStops == null) {
            return;
        }
        io.execute(() -> {
            Layers built = build(current, allRows, allPoints, allStops);
            // Skip the result if the passenger has already chosen something else.
            if (current == selection.getValue()) {
                layers.postValue(built);
            }
        });
    }

    private Layers build(Selection current, List<RouteRow> allRows, List<LinePoint> allPoints,
                         List<MapStop> allStops) {
        // The services of each visible route. Rows arrive ordered Red, Pink, EV.
        Map<String, List<ServiceType>> services = new LinkedHashMap<>();
        for (RouteRow row : allRows) {
            services.computeIfAbsent(row.routeId, id -> new ArrayList<>())
                    .add(ServiceType.valueOf(row.serviceType));
        }
        services.entrySet().removeIf(entry ->
                (current.routeId != null && !current.routeId.equals(entry.getKey()))
                        || (current.service != null
                        && !entry.getValue().contains(current.service)));

        Layers result = new Layers();
        result.selection = current;

        Map<String, List<Point>> lines = new LinkedHashMap<>();
        Map<String, String> lineRoutes = new LinkedHashMap<>();
        for (LinePoint point : allPoints) {
            if (!services.containsKey(point.routeId)) {
                continue;
            }
            // GeoJSON order is longitude first, then latitude.
            lines.computeIfAbsent(point.directionId, id -> new ArrayList<>())
                    .add(Point.fromLngLat(point.longitude, point.latitude));
            lineRoutes.put(point.directionId, point.routeId);
            result.extent.add(new LatLng(point.latitude, point.longitude));
        }

        List<Feature> lineFeatures = new ArrayList<>();
        for (Map.Entry<String, List<Point>> line : lines.entrySet()) {
            String routeId = lineRoutes.get(line.getKey());
            List<ServiceType> onRoute = services.get(routeId);
            Feature feature = Feature.fromGeometry(LineString.fromLngLats(line.getValue()));
            feature.addStringProperty("color", colorOf(onRoute, current.service));
            // With all services shown, a shared line gets dashes in its second colour. Only
            // direction A, otherwise the reversed B dashes would fill the gaps.
            if (current.service == null && onRoute.size() > 1 && line.getKey().endsWith("_A")) {
                feature.addStringProperty("color2", colorOf(onRoute, onRoute.get(1)));
            }
            // Label one direction only, so the two lines do not print the name twice.
            feature.addStringProperty("label",
                    line.getKey().endsWith("_A") ? label(routeId, onRoute) : "");
            lineFeatures.add(feature);
        }

        List<Feature> stopFeatures = new ArrayList<>();
        for (MapStop stop : allStops) {
            List<ServiceType> onRoute = null;
            for (String routeId : stop.routeIds.split(",")) {
                if (services.containsKey(routeId)) {
                    onRoute = services.get(routeId);
                    break;
                }
            }
            if (onRoute == null) {
                continue;
            }
            Feature feature =
                    Feature.fromGeometry(Point.fromLngLat(stop.longitude, stop.latitude));
            feature.addStringProperty("stopId", stop.stopId);
            feature.addStringProperty("name",
                    urdu && stop.nameUr != null ? stop.nameUr : stop.nameEn);
            feature.addStringProperty("color", colorOf(onRoute, current.service));
            stopFeatures.add(feature);
            if (stop.stopId.equals(current.stopId)) {
                result.focusStop = new LatLng(stop.latitude, stop.longitude);
            }
        }

        result.lines = FeatureCollection.fromFeatures(lineFeatures);
        result.stops = FeatureCollection.fromFeatures(stopFeatures);
        return result;
    }

    /** A line shared by two services takes the colour of the chosen one, else of the first. */
    private String colorOf(List<ServiceType> onRoute, @Nullable ServiceType chosen) {
        ServiceType type = chosen != null ? chosen : onRoute.get(0);
        int color = ContextCompat.getColor(getApplication(), ServiceStyle.color(type));
        return String.format("#%06X", color & 0xFFFFFF);
    }

    /** For example "R1 · Red + Pink", so colour is never the only clue. */
    private String label(String routeId, List<ServiceType> onRoute) {
        StringJoiner names = new StringJoiner(" + ");
        for (ServiceType type : onRoute) {
            names.add(LanguagePreference.localized(getApplication())
                    .getString(ServiceStyle.chipName(type)));
        }
        return routeId + " · " + names;
    }
}
