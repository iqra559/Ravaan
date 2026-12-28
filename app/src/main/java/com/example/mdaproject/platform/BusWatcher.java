package com.example.mdaproject.platform;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationChannelCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.lifecycle.Observer;

import com.example.mdaproject.MainActivity;
import com.example.mdaproject.R;
import com.example.mdaproject.data.repository.LiveSnapshot;
import com.example.mdaproject.data.repository.LiveTracking;
import com.example.mdaproject.domain.simulation.RouteLine;
import com.example.mdaproject.domain.tracking.Eta;
import com.example.mdaproject.domain.tracking.LiveBus;

/**
 * "Watch this bus": shows one local notification when the watched bus is 2 stops or about 3 minutes
 * from the chosen stop. It only looks while the app is open: there is no background service.
 * Main thread only.
 */
public class BusWatcher {

    private static final int NEAR_STOPS = 2;
    private static final long NEAR_SECONDS = 3 * 60;
    private static final String CHANNEL = "bus_alerts";

    private final Context context;
    private final LiveTracking tracking;
    private final Observer<LiveSnapshot> observer = this::check;

    /** What is being watched; busId is null when nothing is. */
    private String busId;
    private String directionId;
    private String stopId;

    public BusWatcher(Context context, LiveTracking tracking) {
        this.context = context;
        this.tracking = tracking;
    }

    /** Replaces any earlier watch. */
    public void watch(String newBusId, String newDirectionId, String newStopId) {
        stop();
        busId = newBusId;
        directionId = newDirectionId;
        stopId = newStopId;
        tracking.observeForever(observer);
    }

    public void stop() {
        busId = null;
        tracking.removeObserver(observer);
    }

    public boolean isWatching(String id) {
        return id.equals(busId);
    }

    /** The stop of the current watch. */
    @Nullable
    public String stopId() {
        return busId == null ? null : stopId;
    }

    public void appShown() {
        if (busId != null) {
            tracking.observeForever(observer);
        }
    }

    public void appHidden() {
        tracking.removeObserver(observer);
    }

    private void check(LiveSnapshot live) {
        // While paused or offline there is nothing to measure; keep waiting.
        if (busId == null || !live.isRunning()) {
            return;
        }
        LiveBus bus = live.bus(busId);
        RouteLine line = live.line(directionId);
        if (bus == null || line == null) {
            return;
        }
        Eta eta = null;
        for (int i = 0; i < line.stopCount() && bus.directionId.equals(directionId); i++) {
            if (line.stopId(i).equals(stopId)) {
                eta = Eta.to(bus, line, i);
                break;
            }
        }
        if (eta == null) {
            // The bus has passed the stop or turned round.
            stop();
        } else if (eta.stopsAway <= NEAR_STOPS || eta.seconds <= NEAR_SECONDS) {
            show(live, bus, eta);
            stop();
        }
    }

    @SuppressLint("MissingPermission") // Checked by areNotificationsEnabled.
    private void show(LiveSnapshot live, LiveBus bus, Eta eta) {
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
        String stop = live.stopName(stopId, LanguagePreference.isUrdu(text));

        Intent open = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        manager.notify(bus.busId.hashCode(), new NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_bus)
                .setContentTitle(text.getString(R.string.watch_near_title, bus.label(), stop))
                .setContentText(text.getString(R.string.watch_near_text, time, away))
                .setContentIntent(PendingIntent.getActivity(
                        context, 0, open, PendingIntent.FLAG_IMMUTABLE))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build());
    }
}
