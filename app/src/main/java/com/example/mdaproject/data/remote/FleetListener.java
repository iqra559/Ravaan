package com.example.mdaproject.data.remote;

import com.example.mdaproject.domain.tracking.LiveBus;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Read-only view of the live data. It only remembers the newest values. Main thread only. */
public class FleetListener {

    private final FirebaseDatabase database = FirebaseDatabase.getInstance();
    private final Map<DatabaseReference, ValueEventListener> listeners = new LinkedHashMap<>();
    private final Map<String, List<LiveBus>> busesByRoute = new HashMap<>();

    private boolean connected;
    private boolean fleetReceived;
    private long serverOffsetMs;
    private String fleetState;
    private String sessionId;
    private String routeDataVersion;
    private long updatedAt;

    public void start(List<String> routeIds) {
        stop();
        listen(".info/connected",
                data -> connected = Boolean.TRUE.equals(data.getValue(Boolean.class)));
        listen(".info/serverTimeOffset", data -> serverOffsetMs = number(data));
        listen(FleetPublisher.ROOT + "/simulatorStatus/fleet", data -> {
            fleetState = data.child("state").getValue(String.class);
            sessionId = data.child("sessionId").getValue(String.class);
            routeDataVersion = data.child("routeDataVersion").getValue(String.class);
            updatedAt = number(data.child("updatedAt"));
            fleetReceived = true;
        });
        // The rules allow reading one known route at a time.
        for (String routeId : routeIds) {
            listen(FleetPublisher.ROOT + "/liveLocations/" + routeId, data -> {
                List<LiveBus> buses = new ArrayList<>();
                for (DataSnapshot child : data.getChildren()) {
                    LiveBus bus = parse(child);
                    if (bus != null) {
                        buses.add(bus);
                    }
                }
                busesByRoute.put(routeId, buses);
            });
        }
    }

    public void stop() {
        for (Map.Entry<DatabaseReference, ValueEventListener> entry : listeners.entrySet()) {
            entry.getKey().removeEventListener(entry.getValue());
        }
        listeners.clear();
        busesByRoute.clear();
        fleetReceived = false;
    }

    private void listen(String path, Consumer<DataSnapshot> onData) {
        DatabaseReference reference = database.getReference(path);
        ValueEventListener listener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                onData.accept(snapshot);
            }

            @Override
            public void onCancelled(DatabaseError error) {
                fleetReceived = true;
                // Without data the screens show "not running"; there is nothing to retry.
            }
        };
        listeners.put(reference, listener);
        reference.addValueEventListener(listener);
    }

    private static long number(DataSnapshot data) {
        Object value = data.getValue();
        return value instanceof Number ? ((Number) value).longValue() : 0;
    }

    private static double decimal(DataSnapshot data) {
        Object value = data.getValue();
        return value instanceof Number ? ((Number) value).doubleValue() : Double.NaN;
    }

    /** Returns null for a record with anything important missing. */
    private static LiveBus parse(DataSnapshot data) {
        LiveBus bus = new LiveBus();
        bus.busId = data.child("busId").getValue(String.class);
        bus.routeId = data.child("routeId").getValue(String.class);
        bus.serviceType = data.child("serviceType").getValue(String.class);
        bus.directionId = data.child("directionId").getValue(String.class);
        bus.status = data.child("status").getValue(String.class);
        bus.latitude = decimal(data.child("latitude"));
        bus.longitude = decimal(data.child("longitude"));
        bus.distanceAlongMeters = decimal(data.child("distanceAlongMeters"));
        double bearing = decimal(data.child("bearingDegrees"));
        bus.bearingDegrees = Double.isNaN(bearing) ? 0 : bearing;
        bus.cruiseSpeedKmh = decimal(data.child("cruiseSpeedKmh"));
        if (data.child("currentStopSequenceNo").exists()) {
            bus.currentStopSequenceNo = (int) number(data.child("currentStopSequenceNo"));
        }
        if (data.child("nextStopSequenceNo").exists()) {
            bus.nextStopSequenceNo = (int) number(data.child("nextStopSequenceNo"));
        }
        bus.dwellRemainingMs = number(data.child("dwellRemainingMs"));
        bus.sessionId = data.child("sessionId").getValue(String.class);
        bus.routeDataVersion = data.child("routeDataVersion").getValue(String.class);
        bus.updatedAt = number(data.child("updatedAt"));
        boolean complete = bus.busId != null && bus.routeId != null && bus.serviceType != null
                && bus.directionId != null && bus.status != null && !Double.isNaN(bus.latitude)
                && !Double.isNaN(bus.longitude) && !Double.isNaN(bus.distanceAlongMeters);
        return complete ? bus : null;
    }

    public boolean isConnected() {
        return connected;
    }

    /** False until the fleet status has been read since the last start. */
    public boolean hasFleetStatus() {
        return fleetReceived;
    }

    public long serverNow() {
        return System.currentTimeMillis() + serverOffsetMs;
    }

    public String fleetState() {
        return fleetState;
    }

    public String sessionId() {
        return sessionId;
    }

    public String routeDataVersion() {
        return routeDataVersion;
    }

    public long updatedAt() {
        return updatedAt;
    }

    public List<LiveBus> buses() {
        List<LiveBus> all = new ArrayList<>();
        for (List<LiveBus> buses : busesByRoute.values()) {
            all.addAll(buses);
        }
        return all;
    }
}
