package com.example.mdaproject.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

/** Uses synthetic TEST_ stops, not real places. */
public class NearbyStopsTest {

    /** Degrees of latitude in one metre, for the Earth radius that GeoMath uses. */
    private static final double DEGREES_PER_METER = 180 / (Math.PI * 6_371_000);

    private static NearbyStops.Place north(String id, double meters) {
        return new NearbyStops.Place(id, id, 24.9 + meters * DEGREES_PER_METER, 67.0);
    }

    @Test
    public void keepsOnlyStopsInsideTheRadius() {
        List<NearbyStops.Result> found = NearbyStops.find(
                Arrays.asList(north("TEST_IN", 1999), north("TEST_OUT", 2001)), 24.9, 67.0);
        assertEquals(1, found.size());
        assertEquals("TEST_IN", found.get(0).stopId);
    }

    @Test
    public void sortsNearestFirstAndBreaksTiesById() {
        List<NearbyStops.Result> found = NearbyStops.find(Arrays.asList(
                north("TEST_C", 900), north("TEST_B", 100), north("TEST_A", 900)), 24.9, 67.0);
        assertEquals("TEST_B", found.get(0).stopId);
        assertEquals("TEST_A", found.get(1).stopId);
        assertEquals("TEST_C", found.get(2).stopId);
    }

    @Test
    public void nothingNearbyGivesAnEmptyList() {
        assertTrue(NearbyStops.find(Arrays.asList(north("TEST_FAR", 50_000)), 24.9, 67.0)
                .isEmpty());
    }
}
