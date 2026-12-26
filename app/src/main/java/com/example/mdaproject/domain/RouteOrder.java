package com.example.mdaproject.domain;

import com.example.mdaproject.data.local.entity.RouteRow;

/** List order: Red, Pink, EV; inside a service by route number (R2 before R12). */
public final class RouteOrder {

    private RouteOrder() {
    }

    public static int compare(RouteRow a, RouteRow b) {
        int byService = ServiceType.valueOf(a.serviceType)
                .compareTo(ServiceType.valueOf(b.serviceType));
        return byService != 0 ? byService : Integer.compare(number(a.routeCode), number(b.routeCode));
    }

    /** "R12" gives 12, "EV-1" gives 1. */
    static int number(String routeCode) {
        String digits = routeCode.replaceAll("\\D", "");
        return digits.isEmpty() ? 0 : Integer.parseInt(digits);
    }
}
