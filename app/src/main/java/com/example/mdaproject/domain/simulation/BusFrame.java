package com.example.mdaproject.domain.simulation;

/** A copy of one bus at one moment, safe to read while the engine keeps moving. */
public final class BusFrame {

    public enum Status { MOVING, STOPPED_AT_STOP, TERMINAL_DWELL }

    public String busId;
    public String routeId;
    public String serviceType;
    public String directionId;
    public Status status;
    public double latitude;
    public double longitude;
    public double bearingDegrees;
    public double distanceAlongMeters;
    /** Zero while waiting. */
    public double speedKmh;
    public double cruiseSpeedKmh;
    /** null while between stops. */
    public String currentStopId;
    public int currentStopSequenceNo;
    /** null at the last stop. */
    public String nextStopId;
    public int nextStopSequenceNo;
    public long dwellRemainingMs;
    public long terminalRemainingMs;
    public int tripSequence;
}
