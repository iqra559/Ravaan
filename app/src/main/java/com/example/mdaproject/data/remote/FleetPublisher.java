package com.example.mdaproject.data.remote;

import com.example.mdaproject.domain.simulation.BusFrame;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Writes the simulated fleet to the Realtime Database (paths of spec section 10.6). The field names
 * must match database.rules.json, which rejects anything else.
 */
public class FleetPublisher {

    public static final String ROOT = "KarachiBusTracker";
    private static final long PUBLISH_INTERVAL_MS = 5_000;
    private static final long STALE_AFTER_MS = 15_000;

    /** Everything about the fleet that goes into one write. */
    public static final class Update {
        /** RUNNING, PAUSED or STOPPED. */
        public String state;
        /** Why it is paused, else null. */
        public String pauseReason;
        public String sessionId;
        public String routeDataVersion;
        public long frameSequence;
        public int configuredBusCount;
        /** Empty when stopped. */
        public List<BusFrame> buses;
        /** Routes whose buses are removed when stopped. */
        public List<String> routeIds;
    }

    private final FirebaseDatabase database = FirebaseDatabase.getInstance();
    private long serverOffsetMs;
    private ValueEventListener connectionListener;
    private ValueEventListener offsetListener;

    /** Reports the connection, and keeps track of the server clock. */
    public void listen(Consumer<Boolean> onConnection) {
        connectionListener = listener(snapshot ->
                onConnection.accept(Boolean.TRUE.equals(snapshot.getValue(Boolean.class))));
        offsetListener = listener(snapshot -> {
            Long offset = snapshot.getValue(Long.class);
            serverOffsetMs = offset == null ? 0 : offset;
        });
        database.getReference(".info/connected").addValueEventListener(connectionListener);
        database.getReference(".info/serverTimeOffset").addValueEventListener(offsetListener);
    }

    private static ValueEventListener listener(Consumer<DataSnapshot> onData) {
        return new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                onData.accept(snapshot);
            }

            @Override
            public void onCancelled(DatabaseError error) {
            }
        };
    }

    public void close() {
        if (connectionListener != null) {
            database.getReference(".info/connected").removeEventListener(connectionListener);
            database.getReference(".info/serverTimeOffset").removeEventListener(offsetListener);
        }
    }

    /** Throws away writes that are still waiting, so old positions are not sent later. */
    public void dropPendingWrites() {
        database.purgeOutstandingWrites();
    }

    /** One grouped write. The callback gets null on success, else the error message. */
    public void publish(Update update, Consumer<String> done) {
        DatabaseReference root = database.getReference(ROOT);
        long generatedAt = System.currentTimeMillis() + serverOffsetMs;
        Map<String, Object> changes = new HashMap<>();
        for (BusFrame bus : update.buses) {
            changes.put("liveLocations/" + bus.routeId + "/" + bus.busId,
                    busRecord(bus, update, generatedAt));
        }
        if (update.state.equals("STOPPED")) {
            for (String routeId : update.routeIds) {
                changes.put("liveLocations/" + routeId, null);
            }
        }
        changes.put("simulatorStatus/fleet", fleetRecord(update, generatedAt));
        root.updateChildren(changes,
                (error, ref) -> done.accept(error == null ? null : error.getMessage()));
    }

    private static Map<String, Object> busRecord(BusFrame bus, Update update, long generatedAt) {
        boolean paused = update.state.equals("PAUSED");
        Map<String, Object> record = new HashMap<>();
        record.put("busId", bus.busId);
        record.put("routeId", bus.routeId);
        record.put("serviceType", bus.serviceType);
        record.put("directionId", bus.directionId);
        record.put("latitude", bus.latitude);
        record.put("longitude", bus.longitude);
        record.put("speedKmh", paused ? 0 : bus.speedKmh);
        record.put("cruiseSpeedKmh", bus.cruiseSpeedKmh);
        record.put("bearingDegrees", bus.bearingDegrees);
        record.put("distanceAlongMeters", bus.distanceAlongMeters);
        record.put("status", bus.status.name());
        record.put("source", "SIMULATED");
        // Optional fields are left out, not sent as null.
        if (bus.currentStopId != null) {
            record.put("currentStopId", bus.currentStopId);
            record.put("currentStopSequenceNo", bus.currentStopSequenceNo);
        }
        if (bus.nextStopId != null) {
            record.put("nextStopId", bus.nextStopId);
            record.put("nextStopSequenceNo", bus.nextStopSequenceNo);
        }
        record.put("dwellRemainingMs", bus.dwellRemainingMs);
        record.put("terminalRemainingMs", bus.terminalRemainingMs);
        record.put("paused", paused);
        record.put("sessionId", update.sessionId);
        record.put("routeDataVersion", update.routeDataVersion);
        record.put("tripSequence", bus.tripSequence);
        record.put("frameSequence", update.frameSequence);
        record.put("generatedAt", generatedAt);
        record.put("updatedAt", ServerValue.TIMESTAMP);
        return record;
    }

    private static Map<String, Object> fleetRecord(Update update, long generatedAt) {
        int running = update.state.equals("RUNNING") ? update.buses.size() : 0;
        int moving = 0;
        if (running > 0) {
            for (BusFrame bus : update.buses) {
                if (bus.status == BusFrame.Status.MOVING) {
                    moving++;
                }
            }
        }
        Map<String, Object> record = new HashMap<>();
        record.put("state", update.state);
        record.put("source", "SIMULATED");
        record.put("sessionId", update.sessionId);
        record.put("routeDataVersion", update.routeDataVersion);
        record.put("frameSequence", update.frameSequence);
        record.put("configuredBusCount", update.configuredBusCount);
        record.put("runningBusCount", running);
        record.put("movingBusCount", moving);
        record.put("publishIntervalMs", PUBLISH_INTERVAL_MS);
        record.put("staleAfterMs", STALE_AFTER_MS);
        record.put("generatedAt", generatedAt);
        record.put("updatedAt", ServerValue.TIMESTAMP);
        if (update.pauseReason != null) {
            record.put("pauseReason", update.pauseReason);
        }
        return record;
    }
}
