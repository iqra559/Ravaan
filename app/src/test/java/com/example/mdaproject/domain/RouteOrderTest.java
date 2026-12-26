package com.example.mdaproject.domain;

import static org.junit.Assert.assertEquals;

import com.example.mdaproject.data.local.entity.RouteRow;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class RouteOrderTest {

    @Test
    public void sortsByServiceThenRouteNumber() {
        List<RouteRow> rows = new ArrayList<>(Arrays.asList(row("EV-1", "EV"), row("R12", "RED"),
                row("R1", "PINK"), row("R2", "RED"), row("R1", "RED")));
        rows.sort(RouteOrder::compare);

        List<String> result = new ArrayList<>();
        for (RouteRow r : rows) {
            result.add(r.routeCode + " " + r.serviceType);
        }
        assertEquals("[R1 RED, R2 RED, R12 RED, R1 PINK, EV-1 EV]", result.toString());
    }

    private static RouteRow row(String code, String service) {
        RouteRow row = new RouteRow();
        row.routeCode = code;
        row.serviceType = service;
        return row;
    }
}
