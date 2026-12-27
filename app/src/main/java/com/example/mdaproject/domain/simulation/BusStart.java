package com.example.mdaproject.domain.simulation;

/** Which bus to simulate and where it begins. */
public final class BusStart {

    final String busId;
    final String serviceType;
    final String directionId;
    final double fraction;

    public BusStart(String busId, String serviceType, String directionId, double fraction) {
        this.busId = busId;
        this.serviceType = serviceType;
        this.directionId = directionId;
        this.fraction = fraction;
    }
}
