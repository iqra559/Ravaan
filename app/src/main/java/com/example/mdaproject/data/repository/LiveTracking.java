package com.example.mdaproject.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.lifecycle.LiveData;

import com.example.mdaproject.data.local.AppDatabase;
import com.example.mdaproject.data.local.entity.Stop;
import com.example.mdaproject.data.remote.FirebaseSupport;
import com.example.mdaproject.data.remote.FleetListener;
import com.example.mdaproject.domain.simulation.RouteLine;
import com.example.mdaproject.domain.tracking.LiveBus;
import com.example.mdaproject.domain.tracking.LiveState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;

/**
 * The live fleet for passenger screens. It listens to the database only while some visible screen is
 * observing, and gives the screens a new snapshot at most once a second.
 */
public class LiveTracking extends LiveData<LiveSnapshot> {

    private static final long FIRST_MS = 300;
    private static final long REFRESH_MS = 1_000;
    /** How long the first connection may take before we call it offline. */
    private static final long CONNECT_GRACE_MS = 5_000;

    private final Context context;
    private final AppDatabase database;
    private final Executor io;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable refresh = this::refresh;

    private final Map<String, RouteLine> lines = new HashMap<>();
    private final Map<String, String> stopNames = new HashMap<>();
    private final Map<String, String> urduNames = new HashMap<>();
    private String localVersion;
    private List<String> routeIds;
    private FleetListener listener;
    private long activeSince;
    private boolean wasConnected;

    public LiveTracking(Context context, AppDatabase database, Executor io) {
        this.context = context;
        this.database = database;
        this.io = io;
    }

    @Override
    protected void onActive() {
        activeSince = SystemClock.elapsedRealtime();
        wasConnected = false;
        if (!FirebaseSupport.isConfigured(context)) {
            setValue(snapshot(LiveState.NOT_CONFIGURED, 0, Collections.emptyList()));
            return;
        }
        if (routeIds == null) {
            loadRoutes();
        } else {
            attach();
        }
    }

    @Override
    protected void onInactive() {
        main.removeCallbacks(refresh);
        if (listener != null) {
            listener.stop();
        }
    }

    /** Reads the route shapes once, off the main thread. */
    private void loadRoutes() {
        io.execute(() -> {
            FleetRepository.Fleet fleet = new FleetRepository(database).load();
            if (fleet == null) {
                // The first import is still running.
                main.postDelayed(() -> {
                    if (hasActiveObservers() && routeIds == null) {
                        loadRoutes();
                    }
                }, REFRESH_MS);
                return;
            }
            Map<String, String> names = new HashMap<>();
            Map<String, String> urdu = new HashMap<>();
            for (Stop stop : database.stopDao().getStops()) {
                names.put(stop.stopId, stop.nameEn);
                if (stop.nameUr != null && !stop.nameUr.isEmpty()) {
                    urdu.put(stop.stopId, stop.nameUr);
                }
            }
            main.post(() -> {
                for (RouteLine line : fleet.lines) {
                    lines.put(line.directionId, line);
                }
                stopNames.putAll(names);
                urduNames.putAll(urdu);
                localVersion = fleet.routeDataVersion;
                routeIds = fleet.routeIds;
                if (hasActiveObservers()) {
                    attach();
                }
            });
        });
    }

    private void attach() {
        if (listener == null) {
            listener = new FleetListener();
        }
        // Do not show what was true the last time a screen was open.
        setValue(snapshot(LiveState.LOADING, 0, Collections.emptyList()));
        listener.start(routeIds);
        main.removeCallbacks(refresh);
        main.postDelayed(refresh, FIRST_MS);
    }

    private void refresh() {
        main.postDelayed(refresh, REFRESH_MS);
        wasConnected |= listener.isConnected();
        if ((!wasConnected && SystemClock.elapsedRealtime() - activeSince < CONNECT_GRACE_MS)
                || (listener.isConnected() && !listener.hasFleetStatus())) {
            setValue(snapshot(LiveState.LOADING, 0, Collections.emptyList()));
            return;
        }
        long now = listener.serverNow();
        long age = Math.max(0, now - listener.updatedAt());
        LiveState state = LiveState.evaluate(listener.isConnected(), listener.fleetState(), age,
                localVersion.equals(listener.routeDataVersion()));
        List<LiveBus> buses = new ArrayList<>();
        if (state != LiveState.NOT_RUNNING && state != LiveState.DATA_MISMATCH) {
            for (LiveBus bus : listener.buses()) {
                // Leave out buses of an older session.
                if (bus.sessionId != null && bus.sessionId.equals(listener.sessionId())
                        && localVersion.equals(bus.routeDataVersion)
                        && lines.containsKey(bus.directionId)
                        && (state != LiveState.RUNNING
                        || now - bus.updatedAt <= LiveState.STALE_AFTER_MS)) {
                    buses.add(bus);
                }
            }
            buses.sort((a, b) -> a.busId.compareTo(b.busId));
        }
        setValue(snapshot(state, age / 1000, buses));
    }

    private LiveSnapshot snapshot(LiveState state, long age, List<LiveBus> buses) {
        return new LiveSnapshot(state, age, buses, lines, stopNames, urduNames);
    }
}
