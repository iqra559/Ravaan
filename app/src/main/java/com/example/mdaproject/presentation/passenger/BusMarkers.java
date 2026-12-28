package com.example.mdaproject.presentation.passenger;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.ColorRes;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.mdaproject.R;
import com.example.mdaproject.domain.ServiceType;
import com.example.mdaproject.domain.seed.GeoMath;
import com.example.mdaproject.domain.tracking.LiveBus;
import com.example.mdaproject.domain.tracking.LiveState;

import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.maps.Style;
import org.maplibre.android.style.expressions.Expression;
import org.maplibre.android.style.layers.CircleLayer;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.Point;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The buses on the map: a filled circle in the colour of its service, grey when the position is not
 * live. One source and one circle layer are made when the style loads, above the route and stop
 * layers; after that only the source data changes, at most once a second. A circle layer needs no
 * fonts or pictures and does not cross-fade, so the buses always draw and do not blink.
 */
class BusMarkers {

    /** For tapping. */
    static final String LAYER = "ravaan-bus-layer";
    private static final String SOURCE = "ravaan-buses";
    private static final String TAG = "RavaanMap";
    private static final String RUNNING = LiveState.RUNNING.name();

    /** The shortest time between two changes of the map data. */
    private static final long FRAME_MS = 1_000;
    /** One publish interval. */
    private static final long GLIDE_MS = 5_000;
    /** A longer jump than this is a reconnect or restart, not driving. */
    private static final double MAX_GLIDE_METERS = 300;

    /** Where one marker is coming from and going to. */
    private static final class Marker {
        double fromLatitude;
        double fromLongitude;
        double toLatitude;
        double toLongitude;
        long start;
        String serviceType;
        /** Where the marker was last put on the map. */
        LatLng drawn;

        double part(long now) {
            return Math.min(1, (now - start) / (double) GLIDE_MS);
        }

        double latitude(long now) {
            return fromLatitude + (toLatitude - fromLatitude) * part(now);
        }

        double longitude(long now) {
            return fromLongitude + (toLongitude - fromLongitude) * part(now);
        }
    }

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable frame = this::draw;
    private final Map<String, Marker> markers = new HashMap<>();
    private Style style;
    private long lastDraw;
    /** The data now on the map, to skip updates that change nothing. */
    private String shown = "";
    /** The LiveState of the positions, sent with every bus. */
    private String state = "";

    BusMarkers(Context context) {
        this.context = context;
    }

    /** Call once per style, after the other layers, so the buses are drawn on top of them. */
    void addTo(Style loaded) {
        style = loaded;
        shown = "";
        loaded.addSource(new GeoJsonSource(SOURCE));
        // The last value of the match is the default, for a service it does not know.
        Expression byService = Expression.match(Expression.get("serviceType"),
                Expression.color(color(R.color.ravaan_text_muted)),
                Expression.stop(ServiceType.RED.name(),
                        Expression.color(color(ServiceStyle.color(ServiceType.RED)))),
                Expression.stop(ServiceType.PINK.name(),
                        Expression.color(color(ServiceStyle.color(ServiceType.PINK)))),
                Expression.stop(ServiceType.EV.name(),
                        Expression.color(color(ServiceStyle.color(ServiceType.EV)))));
        // Grey while the position is stale, paused or offline.
        Expression fill = Expression.switchCase(
                Expression.eq(Expression.get("state"), Expression.literal(RUNNING)), byService,
                Expression.color(color(R.color.ravaan_text_muted)));
        // Bigger than a stop, filled, with a white ring.
        loaded.addLayer(new CircleLayer(LAYER, SOURCE).withProperties(
                PropertyFactory.circleColor(fill),
                PropertyFactory.circleRadius(10f),
                PropertyFactory.circleStrokeColor(color(R.color.on_service)),
                PropertyFactory.circleStrokeWidth(3f)));
    }

    private int color(@ColorRes int id) {
        return ContextCompat.getColor(context, id);
    }

    /** @param state anything but RUNNING draws the buses grey and still, as last known positions */
    void show(List<LiveBus> buses, LiveState state) {
        if (style == null || !style.isFullyLoaded()) {
            return;
        }
        boolean live = state == LiveState.RUNNING;
        this.state = state.name();
        long now = SystemClock.elapsedRealtime();
        Map<String, Marker> next = new HashMap<>();
        for (LiveBus bus : buses) {
            if (!validPosition(bus.latitude, bus.longitude)) {
                Log.w(TAG, "Bus " + bus.busId + " has no valid position");
                continue;
            }
            Marker marker = markers.get(bus.busId);
            if (marker == null || !live || GeoMath.distanceMeters(marker.toLatitude,
                    marker.toLongitude, bus.latitude, bus.longitude) > MAX_GLIDE_METERS) {
                // Appear at the new place.
                marker = new Marker();
                marker.fromLatitude = marker.toLatitude = bus.latitude;
                marker.fromLongitude = marker.toLongitude = bus.longitude;
            } else if (marker.toLatitude != bus.latitude || marker.toLongitude != bus.longitude) {
                marker.fromLatitude = marker.latitude(now);
                marker.fromLongitude = marker.longitude(now);
                marker.toLatitude = bus.latitude;
                marker.toLongitude = bus.longitude;
                marker.start = now;
            }
            marker.serviceType = bus.serviceType;
            next.put(bus.busId, marker);
        }
        markers.clear();
        markers.putAll(next);
        draw();
    }

    /** A real place on Earth; 0,0 is what a missing value reads as. */
    private static boolean validPosition(double latitude, double longitude) {
        return Math.abs(latitude) <= 90 && Math.abs(longitude) <= 180
                && (latitude != 0 || longitude != 0);
    }

    /** Where the marker is on the map now, or null. */
    @Nullable
    LatLng position(String busId) {
        Marker marker = markers.get(busId);
        return marker == null ? null : marker.drawn;
    }

    /** Stops the animation, for when the map is not visible. */
    void pause() {
        main.removeCallbacks(frame);
    }

    /** Forgets the style, which is about to be destroyed. */
    void clear() {
        pause();
        markers.clear();
        style = null;
    }

    private void draw() {
        main.removeCallbacks(frame);
        if (style == null || !style.isFullyLoaded()) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (now - lastDraw < FRAME_MS) {
            main.postDelayed(frame, FRAME_MS - (now - lastDraw));
            return;
        }
        boolean moving = false;
        List<Feature> features = new ArrayList<>(markers.size());
        for (Map.Entry<String, Marker> entry : markers.entrySet()) {
            Marker marker = entry.getValue();
            moving |= marker.part(now) < 1
                    && (marker.fromLatitude != marker.toLatitude
                    || marker.fromLongitude != marker.toLongitude);
            marker.drawn = new LatLng(marker.latitude(now), marker.longitude(now));
            Feature feature = Feature.fromGeometry(Point.fromLngLat(
                    marker.drawn.getLongitude(), marker.drawn.getLatitude()));
            feature.addStringProperty("busId", entry.getKey());
            feature.addStringProperty("serviceType", marker.serviceType);
            feature.addStringProperty("state", state);
            features.add(feature);
        }
        FeatureCollection data = FeatureCollection.fromFeatures(features);
        String json = data.toJson();
        GeoJsonSource source = style.getSourceAs(SOURCE);
        if (source != null && !json.equals(shown)) {
            source.setGeoJson(data);
            shown = json;
            lastDraw = now;
            Log.d(TAG, "Bus features set: " + features.size() + " (" + state + ")");
        }
        if (moving) {
            main.postDelayed(frame, FRAME_MS);
        }
    }
}
