package com.example.mdaproject.platform;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationChannelCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;

import com.example.mdaproject.MainActivity;
import com.example.mdaproject.R;
import com.example.mdaproject.data.repository.LiveSnapshot;
import com.example.mdaproject.data.repository.LiveTracking;
import com.example.mdaproject.domain.simulation.RouteLine;
import com.example.mdaproject.domain.tracking.Eta;
import com.example.mdaproject.domain.tracking.LiveBus;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * "Watch this bus": shows one local notification when the watched bus is 2 stops or about 3 minutes
 * from the chosen stop. It only looks while the app is open: there is no background service.
 * Main thread only.
 */
public class BusWatcher {

    private static final int NEAR_STOPS = 2;
    private static final long NEAR_SECONDS = 3 * 60;
    private static final String CHANNEL = "bus_alerts";

    /** One watched bus and the stop the passenger is waiting at. */
    public static final class Watch {
        public final String busId;
        public final String label;
        public final String serviceType;
        public final String directionId;
        public final String stopId;

        private Watch(LiveBus bus, String stopId) {
            this.busId = bus.busId;
            this.label = bus.label();
            this.serviceType = bus.serviceType;
            this.directionId = bus.directionId;
            this.stopId = stopId;
        }
    }

    private final Context context;
    private final LiveTracking tracking;
    private final Observer<LiveSnapshot> observer = this::check;
    /** By bus id, oldest first. Kept in memory only. */
    private final Map<String, Watch> watches = new LinkedHashMap<>();
    private final MutableLiveData<List<Watch>> list = new MutableLiveData<>(new ArrayList<>());

    public BusWatcher(Context context, LiveTracking tracking) {
        this.context = context;
        this.tracking = tracking;
    }

    /** The watched buses; changes when one is added or removed. */
    public LiveData<List<Watch>> getWatches() {
        return list;
    }

    /** Watching the same bus again changes its stop. */
    public void watch(LiveBus bus, String stopId) {
        watches.put(bus.busId, new Watch(bus, stopId));
        publish();
        tracking.observeForever(observer);
    }

    public void stop(String busId) {
        if (watches.remove(busId) != null) {
            publish();
        }
        if (watches.isEmpty()) {
            tracking.removeObserver(observer);
        }
    }

    public boolean isWatching(String busId) {
        return watches.containsKey(busId);
    }

    /** The stop chosen for a watched bus, or null. */
    @Nullable
    public String stopId(String busId) {
        Watch watch = watches.get(busId);
        return watch == null ? null : watch.stopId;
    }

    public void appShown() {
        if (!watches.isEmpty()) {
            tracking.observeForever(observer);
        }
    }

    public void appHidden() {
        tracking.removeObserver(observer);
    }

    private void publish() {
        list.setValue(new ArrayList<>(watches.values()));
    }

    /** Time to the chosen stop, or null if the bus is not on its way there right now. */
    @Nullable
    public static Eta etaFor(Watch watch, LiveSnapshot live) {
        LiveBus bus = live.bus(watch.busId);
        RouteLine line = live.line(watch.directionId);
        if (bus == null || line == null || !bus.directionId.equals(watch.directionId)) {
            return null;
        }
        for (int i = 0; i < line.stopCount(); i++) {
            if (line.stopId(i).equals(watch.stopId)) {
                return Eta.to(bus, line, i);
            }
        }
        return null;
    }

    private void check(LiveSnapshot live) {
        // While paused or offline there is nothing to measure; keep waiting.
        if (!live.isRunning()) {
            return;
        }
        for (Watch watch : new ArrayList<>(watches.values())) {
            LiveBus bus = live.bus(watch.busId);
            if (bus == null) {
                continue;
            }
            Eta eta = etaFor(watch, live);
            if (eta == null) {
                // The bus has passed the stop or turned round.
                stop(watch.busId);
            } else if (eta.stopsAway <= NEAR_STOPS || eta.seconds <= NEAR_SECONDS) {
                show(live, watch, eta);
                stop(watch.busId);
            }
        }
    }

    @SuppressLint("MissingPermission") // Checked by areNotificationsEnabled.
    private void show(LiveSnapshot live, Watch watch, Eta eta) {
        NotificationManagerCompat manager = NotificationManagerCompat.from(context);
        if (!manager.areNotificationsEnabled()) {
            return;
        }
        // The words follow the language chosen in the app.
        Context text = LanguagePreference.localized(context);
        manager.createNotificationChannel(new NotificationChannelCompat.Builder(
                CHANNEL, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName(text.getString(R.string.watch_channel))
                .build());

        String time = eta.minutes() == 0 ? text.getString(R.string.arriving)
                : text.getString(R.string.eta_minutes, eta.minutes());
        String away = eta.stopsAway == 0 ? text.getString(R.string.at_stop)
                : text.getResources().getQuantityString(
                        R.plurals.stops_away, eta.stopsAway, eta.stopsAway);
        String stop = live.stopName(watch.stopId, LanguagePreference.isUrdu(text));

        Intent open = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        manager.notify(watch.busId.hashCode(), new NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_bus)
                .setContentTitle(text.getString(R.string.watch_near_title, watch.label, stop))
                .setContentText(text.getString(R.string.watch_near_text, time, away))
                .setContentIntent(PendingIntent.getActivity(
                        context, 0, open, PendingIntent.FLAG_IMMUTABLE))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build());
    }
}
