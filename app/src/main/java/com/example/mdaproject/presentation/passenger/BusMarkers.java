package com.example.mdaproject.presentation.passenger;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.example.mdaproject.R;
import com.example.mdaproject.domain.ServiceType;
import com.example.mdaproject.domain.seed.GeoMath;
import com.example.mdaproject.domain.tracking.LiveBus;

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
 * The buses on the map: a pill with a bus icon and label, above an arrow that points the way the bus
 * is going. Positions arrive every five seconds, so the markers glide from one to the next.
 */
class BusMarkers {

    /** For tapping. */
    static final String PILL_LAYER = "ravaan-bus-pills";
    static final String ARROW_LAYER = "ravaan-bus-arrows";
    private static final String SOURCE = "ravaan-buses";

    /** Five small steps a second look smooth and are easy on a slow computer. */
    private static final long FRAME_MS = 200;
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
        String pill;
        String arrow;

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

    BusMarkers(Context context) {
        this.context = context;
    }

    /** Call after the other layers, so the buses are drawn on top of them. */
    void addTo(Style loaded) {
        style = loaded;
        loaded.addSource(new GeoJsonSource(SOURCE));
        loaded.addLayer(new SymbolLayer(ARROW_LAYER, SOURCE).withProperties(
                PropertyFactory.iconImage(Expression.get("arrow")),
                PropertyFactory.iconRotate(Expression.get("bearing")),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)));
        loaded.addLayer(new SymbolLayer(PILL_LAYER, SOURCE).withProperties(
                PropertyFactory.iconImage(Expression.get("pill")),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconOffset(new Float[]{0f, -14f}),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)));
    }

    /** @param live false draws the buses grey and still, as last known positions */
    void show(List<LiveBus> buses, boolean live) {
        if (style == null || !style.isFullyLoaded()) {
            return;
        }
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
            int color = ContextCompat.getColor(context, live
                    ? ServiceStyle.color(ServiceType.valueOf(bus.serviceType))
                    : R.color.ravaan_text_muted);
            marker.pill = pillImage(bus.label(), color);
            marker.arrow = arrowImage(color);
            next.put(bus.busId, marker);
        }
        markers.clear();
        markers.putAll(next);
        draw();
    }

    /** Where the marker is drawn right now, or null. */
    @Nullable
    LatLng position(String busId) {
        Marker marker = markers.get(busId);
        long now = SystemClock.elapsedRealtime();
        return marker == null ? null : new LatLng(marker.latitude(now), marker.longitude(now));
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
        boolean moving = false;
        List<Feature> features = new ArrayList<>(markers.size());
        for (Map.Entry<String, Marker> entry : markers.entrySet()) {
            Marker marker = entry.getValue();
            moving |= marker.part(now) < 1
                    && (marker.fromLatitude != marker.toLatitude
                    || marker.fromLongitude != marker.toLongitude);
            Feature feature = Feature.fromGeometry(
                    Point.fromLngLat(marker.longitude(now), marker.latitude(now)));
            feature.addStringProperty("busId", entry.getKey());
            feature.addStringProperty("pill", marker.pill);
            feature.addStringProperty("arrow", marker.arrow);
            feature.addNumberProperty("bearing", marker.bearing);
            features.add(feature);
        }
        GeoJsonSource source = style.getSourceAs(SOURCE);
        if (source != null) {
            source.setGeoJson(FeatureCollection.fromFeatures(features));
        }
        if (moving) {
            main.postDelayed(frame, FRAME_MS);
        }
    }

    private float dp(float value) {
        return value * context.getResources().getDisplayMetrics().density;
    }

    /** A rounded pill with a bus icon and the label, made once per label and colour. */
    private String pillImage(String label, int color) {
        String name = "pill-" + label + "-" + color;
        if (style.getImage(name) != null) {
            return name;
        }
        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setColor(ContextCompat.getColor(context, R.color.on_service));
        text.setTextSize(dp(12));
        text.setTypeface(ResourcesCompat.getFont(context, R.font.inter_bold));

        int height = Math.round(dp(24));
        int icon = Math.round(dp(14));
        int left = Math.round(dp(8));
        int gap = Math.round(dp(4));
        int width = Math.round(left + icon + gap + text.measureText(label) + dp(9));
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        // A white edge keeps the pill clear of a route line of the same colour.
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(ContextCompat.getColor(context, R.color.on_service));
        canvas.drawRoundRect(new RectF(0, 0, width, height), height / 2f, height / 2f, fill);
        float edge = dp(1.5f);
        fill.setColor(color);
        canvas.drawRoundRect(new RectF(edge, edge, width - edge, height - edge),
                height / 2f, height / 2f, fill);

        Drawable bus = AppCompatResources.getDrawable(context, R.drawable.ic_bus);
        if (bus != null) {
            bus = bus.mutate();
            bus.setTint(ContextCompat.getColor(context, R.color.on_service));
            int top = (height - icon) / 2;
            bus.setBounds(left, top, left + icon, top + icon);
            bus.draw(canvas);
        }
        canvas.drawText(label, left + icon + gap,
                height / 2f - (text.ascent() + text.descent()) / 2, text);
        style.addImage(name, bitmap);
        return name;
    }

    /** A white disc with an arrow pointing north; the layer turns it to the bearing. */
    private String arrowImage(int color) {
        String name = "arrow-" + color;
        if (style.getImage(name) != null) {
            return name;
        }
        float size = dp(24);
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
        style.addImage(name, bitmap);
        return name;
    }
}
