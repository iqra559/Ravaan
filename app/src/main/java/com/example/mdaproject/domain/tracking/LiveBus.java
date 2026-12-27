package com.example.mdaproject.domain.tracking;

/** One bus as last read from the database. */
public final class LiveBus {

    public String busId;
    public String routeId;
    public String serviceType;
    public String directionId;
    public double latitude;
    public double longitude;
    public double distanceAlongMeters;
    /** Compass direction of travel, 0 is north. */
    public double bearingDegrees;
    public double cruiseSpeedKmh;
    /** MOVING, STOPPED_AT_STOP or TERMINAL_DWELL. */
    public String status;
    /** -1 while between stops. */
    public int currentStopSequenceNo = -1;
    /** -1 at the last stop. */
    public int nextStopSequenceNo = -1;
    public long dwellRemainingMs;
    public String sessionId;
    public String routeDataVersion;
    /** Server time of the write. */
    public long updatedAt;

    /** For example "R1-02", or "R1-P02" for Pink, which numbers its buses the same way. */
    public String label() {
        String number = busId.substring(busId.lastIndexOf('-') + 1);
        return routeId + (serviceType.equals("PINK") ? "-P" : "-") + number;
    }
}
