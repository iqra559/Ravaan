package com.example.mdaproject.presentation.passenger;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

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
import org.maplibre.android.style.layers.Property;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.layers.SymbolLayer;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.Point;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The buses on the map: an arrow that points the way the bus is going, with its label above, both in
 * the colour of its service (grey when the position is not live). One source and one layer are made
 * when the style loads; after that only the source data changes, at most once a second, so the map
 * does not blink. The layer picks the colour from the properties of each bus. Positions arrive every five
 * seconds, so the markers move towards the new one in one-second steps.
 */
class BusMarkers {

    /** For tapping. */
    static final String LAYER = "ravaan-bus-layer";
    private static final String SOURCE = "ravaan-buses";
    /** Names of the arrow pictures; a service adds its own name to the first. */
    private static final String ARROW = "bus-arrow-";
    private static final String GREY_ARROW = "bus-arrow-grey";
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
        double bearing;
        String label;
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
        // All four pictures are made now, so updates never add any.
        for (ServiceType type : ServiceType.values()) {
            loaded.addImage(ARROW + type.name(), arrow(color(ServiceStyle.color(type))));
        }
        loaded.addImage(GREY_ARROW, arrow(color(R.color.ravaan_text_muted)));

        loaded.addSource(new GeoJsonSource(SOURCE));
        Expression textColor = whenLive(byService(
                Expression.color(color(ServiceStyle.color(ServiceType.RED))),
                Expression.color(color(ServiceStyle.color(ServiceType.PINK))),
                Expression.color(color(ServiceStyle.color(ServiceType.EV)))),
                Expression.color(color(R.color.ravaan_text_muted)));
        Expression picture = whenLive(byService(
                Expression.literal(ARROW + ServiceType.RED.name()),
                Expression.literal(ARROW + ServiceType.PINK.name()),
                Expression.literal(ARROW + ServiceType.EV.name())),
                Expression.literal(GREY_ARROW));
        loaded.addLayer(new SymbolLayer(LAYER, SOURCE).withProperties(
                PropertyFactory.iconImage(picture),
                PropertyFactory.iconRotate(Expression.get("bearing")),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.textField(Expression.get("label")),
                // The same font as the stop names: the map server provides it.
                PropertyFactory.textFont(new String[]{"Noto Sans Regular"}),
                PropertyFactory.textSize(13f),
                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_BOTTOM),
                PropertyFactory.textOffset(new Float[]{0f, -1.2f}),
                PropertyFactory.textColor(textColor),
                PropertyFactory.textHaloColor(color(R.color.on_service)),
                PropertyFactory.textHaloWidth(2.5f),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true)));
    }

    /** {@code live} while the bus position is live, else {@code other} (stale, paused, offline). */
    private static Expression whenLive(Expression live, Expression other) {
        return Expression.switchCase(
                Expression.eq(Expression.get("state"), Expression.literal(RUNNING)), live, other);
    }

    private static Expression byService(Expression red, Expression pink, Expression ev) {
        return Expression.match(Expression.get("serviceType"), red,
                Expression.stop(ServiceType.PINK.name(), pink),
                Expression.stop(ServiceType.EV.name(), ev));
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
            marker.bearing = bus.bearingDegrees;
            marker.label = bus.label();
            marker.serviceType = bus.serviceType;
            next.put(bus.busId, marker);
        }
        markers.clear();
        markers.putAll(next);
        draw();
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
            feature.addStringProperty("label", marker.label);
            feature.addStringProperty("serviceType", marker.serviceType);
            feature.addStringProperty("state", state);
            feature.addNumberProperty("bearing", marker.bearing);
            features.add(feature);
        }
        FeatureCollection data = FeatureCollection.fromFeatures(features);
        String json = data.toJson();
        GeoJsonSource source = style.getSourceAs(SOURCE);
        if (source != null && !json.equals(shown)) {
            source.setGeoJson(data);
            shown = json;
            lastDraw = now;
        }
        if (moving) {
            main.postDelayed(frame, FRAME_MS);
        }
    }

    private float dp(float value) {
        return value * context.getResources().getDisplayMetrics().density;
    }

    /** A white disc with an arrow pointing north; the layer turns it to the bearing. */
    private Bitmap arrow(int color) {
        float size = dp(26);
        Bitmap bitmap = Bitmap.createBitmap(
                Math.round(size), Math.round(size), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        canvas.drawCircle(size / 2, size / 2, size / 2, paint);
        paint.setColor(ContextCompat.getColor(context, R.color.on_service));
        canvas.drawCircle(size / 2, size / 2, size / 2 - dp(3), paint);
        paint.setColor(color);
        Path arrow = new Path();
        arrow.moveTo(size / 2, dp(5));
        arrow.lineTo(size - dp(7), size - dp(7));
        arrow.lineTo(size / 2, size - dp(10));
        arrow.lineTo(dp(7), size - dp(7));
        arrow.close();
        canvas.drawPath(arrow, paint);
        return bitmap;
    }
}
