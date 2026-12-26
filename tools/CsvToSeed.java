import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Turns the group's route CSV into the seed file packaged with the app.
 * Run from the project folder after every CSV change:
 *
 *   java tools/CsvToSeed.java
 *
 * Coordinates and names are copied as they are; nothing is made up or "corrected".
 * The bus list (4 per route service) is written into the same seed file.
 */
public class CsvToSeed {

    private static final Path CSV = Path.of("docs/data/ravaan_route_data.csv");
    private static final Path OUT = Path.of("app/src/main/assets/route_seed.json");
    private static final int BUSES_PER_SERVICE = 4;

    /** One CSV row. */
    private record Row(int line, String routeId, String services, String direction, int sequence,
                       String type, String nameEn, String nameUr, String lat, String lon,
                       String source) {
    }

    /** One physical stop, shared by every route that lists the same name. */
    private record Stop(String id, String nameEn, String nameUr, String lat, String lon,
                        String source) {
    }

    public static void main(String[] args) throws Exception {
        // routeId -> direction (A/B) -> sequence -> row (maps keep CSV order / sequence order)
        Map<String, Map<String, TreeMap<Integer, Row>>> routes = new LinkedHashMap<>();
        Map<String, String> services = new LinkedHashMap<>();
        Map<String, Stop> stops = new LinkedHashMap<>();

        List<String> lines = Files.readAllLines(CSV, StandardCharsets.UTF_8);
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) {
                continue;
            }
            Row row = parse(i + 1, lines.get(i));
            check(row.direction.equals("A") || row.direction.equals("B"), row, "direction must be A or B");
            check(row.type.equals("STOP") || row.type.equals("WAYPOINT"), row, "point_type must be STOP or WAYPOINT");

            String previous = services.putIfAbsent(row.routeId, row.services);
            check(previous == null || previous.equals(row.services), row, "service_type differs within one route");

            Row duplicate = routes.computeIfAbsent(row.routeId, k -> new TreeMap<>())
                    .computeIfAbsent(row.direction, k -> new TreeMap<>())
                    .put(row.sequence, row);
            check(duplicate == null, row, "duplicate sequence number");

            if (row.type.equals("STOP")) {
                String id = stopId(row.nameEn);
                Stop known = stops.get(id);
                if (known == null) {
                    stops.put(id, new Stop(id, row.nameEn, row.nameUr, row.lat, row.lon, row.source));
                } else {
                    check(known.lat.equals(row.lat) && known.lon.equals(row.lon), row,
                            "stop '" + row.nameEn + "' has different coordinates on another row");
                }
            }
        }

        StringBuilder json = new StringBuilder();
        json.append("\"sourceNotes\":").append(quote("Stop names from news/route listings; coordinates"
                + " approximate and not yet verified. Route lines are approximate.")).append(",\n");

        json.append("\"categories\":[\n")
                .append(category("RED", "Red Bus", "ریڈ بس")).append(",\n")
                .append(category("PINK", "Pink Bus", "پنک بس")).append(",\n")
                .append(category("EV", "EV Bus", "ای وی بس")).append("\n],\n");

        List<String> stopJson = new ArrayList<>();
        for (Stop s : stops.values()) {
            stopJson.add("{\"stopId\":" + quote(s.id) + ",\"nameEn\":" + quote(s.nameEn)
                    + ",\"nameUr\":" + quote(s.nameUr) + ",\"latitude\":" + s.lat
                    + ",\"longitude\":" + s.lon + ",\"source\":" + quote(s.source) + "}");
        }
        json.append(array("stops", stopJson)).append(",\n");

        List<String> routeJson = new ArrayList<>();
        List<String> busJson = new ArrayList<>();
        for (Map.Entry<String, Map<String, TreeMap<Integer, Row>>> route : routes.entrySet()) {
            String routeId = route.getKey();
            TreeMap<Integer, Row> up = route.getValue().get("A");
            if (up == null) {
                throw new IllegalStateException(routeId + " has no direction A rows");
            }
            List<Row> a = new ArrayList<>(up.values());
            List<Row> b;
            if (route.getValue().containsKey("B")) {
                b = new ArrayList<>(route.getValue().get("B").values());
            } else {
                b = new ArrayList<>(a);
                Collections.reverse(b);
            }

            List<String> serviceList = new ArrayList<>();
            for (String service : services.get(routeId).split("\\+")) {
                serviceList.add(service.trim());
            }
            routeJson.add("{\"routeId\":" + quote(routeId) + ",\"services\":["
                    + String.join(",", serviceList.stream().map(CsvToSeed::quote).toList())
                    + "],\"directions\":[\n" + direction(routeId, "A", a) + ",\n"
                    + direction(routeId, "B", b) + "]}");

            // Buses 1 and 2 start on A, 3 and 4 on B. Odd and even buses start at 15% and 60% of
            // the line; PINK starts at 30% and 75% so it never sits on top of a RED bus.
            for (String service : serviceList) {
                for (int n = 1; n <= BUSES_PER_SERVICE; n++) {
                    String busId = "SIM-" + routeId + (service.equals("EV") ? "" : "-" + service)
                            + String.format(Locale.ROOT, "-%02d", n);
                    busJson.add("{\"busId\":" + quote(busId) + ",\"routeId\":" + quote(routeId)
                            + ",\"serviceType\":" + quote(service)
                            + ",\"initialDirectionId\":" + quote(routeId + (n <= 2 ? "_A" : "_B"))
                            + ",\"initialFraction\":" + startFraction(service, n) + "}");
                }
            }
        }
        json.append(array("routes", routeJson)).append(",\n");
        json.append(array("buses", busJson));

        // The version is a fingerprint of the content, so any data change triggers a re-import.
        String body = json.toString();
        String out = "{\n\"routeDataVersion\":" + quote(hash(body)) + ",\n" + body + "\n}\n";
        Files.createDirectories(OUT.getParent());
        Files.writeString(OUT, out, StandardCharsets.UTF_8);
        System.out.println("Wrote " + OUT + ": " + routes.size() + " routes, " + stops.size()
                + " stops, " + busJson.size() + " buses");
    }

    private static String startFraction(String service, int busNumber) {
        boolean odd = busNumber % 2 == 1;
        if (service.equals("PINK")) {
            return odd ? "0.30" : "0.75";
        }
        return odd ? "0.15" : "0.60";
    }

    private static String direction(String routeId, String code, List<Row> rows) {
        List<String> points = new ArrayList<>();
        List<String> routeStops = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            points.add("{\"sequence\":" + i + ",\"type\":" + quote(row.type)
                    + ",\"latitude\":" + row.lat + ",\"longitude\":" + row.lon + "}");
            if (row.type.equals("STOP")) {
                routeStops.add("{\"sequence\":" + routeStops.size() + ",\"stopId\":"
                        + quote(stopId(row.nameEn)) + ",\"pointSequence\":" + i + "}");
            }
        }
        return "{\"directionId\":" + quote(routeId + "_" + code) + ",\"code\":" + quote(code) + ",\n"
                + array("points", points) + ",\n" + array("stops", routeStops) + "}";
    }

    private static Row parse(int line, String text) {
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (c == ',' && !quoted) {
                cells.add(cell.toString().trim());
                cell.setLength(0);
            } else {
                cell.append(c);
            }
        }
        cells.add(cell.toString().trim());
        if (cells.size() != 12) {
            throw new IllegalStateException("CSV line " + line + ": expected 12 columns, found " + cells.size());
        }
        // Fails here with a clear number error if a coordinate or sequence is not a number.
        Double.parseDouble(cells.get(7));
        Double.parseDouble(cells.get(8));
        return new Row(line, cells.get(0), cells.get(1), cells.get(2), Integer.parseInt(cells.get(3)),
                cells.get(4), cells.get(5), cells.get(6), cells.get(7), cells.get(8), cells.get(9));
    }

    private static void check(boolean ok, Row row, String message) {
        if (!ok) {
            throw new IllegalStateException("CSV line " + row.line + ": " + message);
        }
    }

    private static String stopId(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    private static String category(String type, String en, String ur) {
        return "{\"serviceType\":" + quote(type) + ",\"nameEn\":" + quote(en) + ",\"nameUr\":" + quote(ur) + "}";
    }

    private static String array(String name, List<String> items) {
        return "\"" + name + "\":[\n" + String.join(",\n", items) + "\n]";
    }

    private static String quote(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static String hash(String text) throws NoSuchAlgorithmException, IOException {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        return String.format("%02x%02x%02x%02x", digest[0], digest[1], digest[2], digest[3]);
    }
}
