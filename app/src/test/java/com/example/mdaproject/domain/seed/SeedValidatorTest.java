package com.example.mdaproject.domain.seed;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Each test starts from the real packaged seed, breaks one thing and checks that the
 * validator notices. Unit tests run with the app module as the working folder.
 */
public class SeedValidatorTest {

    private SeedData seed;

    @Before
    public void loadSeed() throws IOException {
        String json = new String(Files.readAllBytes(Paths.get("src/main/assets/route_seed.json")),
                StandardCharsets.UTF_8);
        seed = new Gson().fromJson(json, SeedData.class);
    }

    @Test
    public void packagedSeedIsValid() {
        assertEquals("[]", SeedValidator.validate(seed).toString());
    }

    @Test
    public void packagedSeedHasTheAgreedRouteSet() {
        assertEquals(6, seed.routes.size());
        assertEquals(8, seed.routes.stream().mapToInt(r -> r.services.size()).sum());
        assertEquals(32, seed.buses.size());
        Map<String, Integer> busesPerService = new HashMap<>();
        for (SeedData.Bus bus : seed.buses) {
            busesPerService.merge(bus.routeId + " " + bus.serviceType, 1, Integer::sum);
        }
        assertEquals(8, busesPerService.size());
        assertTrue(busesPerService.values().stream().allMatch(count -> count == 4));
    }

    @Test
    public void directionBIsAReversed() {
        for (SeedData.Route route : seed.routes) {
            List<SeedData.RouteStop> a = route.directions.get(0).stops;
            List<SeedData.RouteStop> b = route.directions.get(1).stops;
            assertEquals(a.size(), b.size());
            for (int i = 0; i < a.size(); i++) {
                assertEquals(a.get(i).stopId, b.get(b.size() - 1 - i).stopId);
            }
        }
    }

    @Test
    public void pinkBusesDoNotStartOnTopOfRedBuses() {
        for (SeedData.Bus red : seed.buses) {
            for (SeedData.Bus pink : seed.buses) {
                if (red.routeId.equals(pink.routeId) && red.serviceType.equals("RED")
                        && pink.serviceType.equals("PINK")) {
                    double gap = Math.abs(positionAlongA(red) - positionAlongA(pink));
                    assertTrue(red.busId + " and " + pink.busId, gap > 0.09);
                }
            }
        }
    }

    /** Where a bus starts, measured along direction A (B is the same line backwards). */
    private static double positionAlongA(SeedData.Bus bus) {
        return bus.initialDirectionId.endsWith("_A") ? bus.initialFraction : 1 - bus.initialFraction;
    }

    @Test
    public void rejectsDuplicatePointSequence() {
        firstDirection().points.get(1).sequence = 0;
        assertRejected("point sequences");
    }

    @Test
    public void rejectsDuplicateStopSequence() {
        firstDirection().stops.get(1).sequence = 0;
        assertRejected("stop sequences");
    }

    @Test
    public void rejectsCoordinatesOutsideKarachi() {
        seed.stops.get(0).latitude = 31.52; // Lahore
        assertRejected("outside Karachi");
    }

    @Test
    public void rejectsSwappedLatitudeAndLongitude() {
        SeedData.Point point = firstDirection().points.get(0);
        double latitude = point.latitude;
        point.latitude = point.longitude;
        point.longitude = latitude;
        assertRejected("outside Karachi");
    }

    @Test
    public void rejectsDirectionWithOnePoint() {
        SeedData.Direction direction = firstDirection();
        direction.points = direction.points.subList(0, 1);
        assertRejected("at least 2 points");
    }

    @Test
    public void rejectsUnconnectedTerminals() {
        List<SeedData.Point> b = seed.routes.get(0).directions.get(1).points;
        b.get(0).latitude += 0.001;
        assertRejected("do not connect");
    }

    private SeedData.Direction firstDirection() {
        return seed.routes.get(0).directions.get(0);
    }

    private void assertRejected(String expected) {
        List<String> errors = SeedValidator.validate(seed);
        assertTrue(errors.toString(), errors.stream().anyMatch(e -> e.contains(expected)));
    }
}
