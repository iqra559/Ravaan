package com.example.mdaproject.domain.tracking;

/** Whether live arrivals can be shown, and if not, why. */
public enum LiveState {
    NOT_CONFIGURED, LOADING, OFFLINE, DATA_MISMATCH, NOT_RUNNING, PAUSED, STALE, RUNNING;

    /** A status without an update for longer than this is not trusted. */
    public static final long STALE_AFTER_MS = 30_000;

    /**
     * @param fleetState RUNNING, PAUSED, STOPPED, or null when nothing was ever published
     * @param ageMs      time since the last update
     */
    public static LiveState evaluate(boolean connected, String fleetState, long ageMs,
                                     boolean sameRouteData) {
        if (!connected) {
            return OFFLINE;
        }
        if (fleetState == null || fleetState.equals("STOPPED")) {
            return NOT_RUNNING;
        }
        if (!sameRouteData) {
            return DATA_MISMATCH;
        }
        if (ageMs > STALE_AFTER_MS) {
            return STALE;
        }
        return fleetState.equals("RUNNING") ? RUNNING : PAUSED;
    }
}
