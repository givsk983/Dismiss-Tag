package io.github.appprivacyprofile;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.function.BooleanSupplier;

final class OpenCellIdLookup {
    static final int RADIUS_METERS = 900;
    private static final int PAGE_SIZE = 50;
    private static final int MAX_PAGES = 3;
    private static final double EARTH_RADIUS = 6371008.8;
    private static final int UNKNOWN = Integer.MAX_VALUE;

    static final class Unavailable extends IOException {
        Unavailable(String message) {
            super(message);
        }
    }

    static final class Match {
        final SystemCellProfile profile;
        final double distance;
        final int samples;

        Match(SystemCellProfile profile, double distance, int samples) {
            this.profile = profile;
            this.distance = distance;
            this.samples = samples;
        }

        String summary() {
            return "LTE " + profile.mcc + "/" + profile.mnc + " · CI " + profile.ci
                    + " · TAC " + profile.tac + " · 约 " + Math.round(distance) + " 米";
        }
    }

    static Match find(String key, double lat, double lon, BooleanSupplier current) throws IOException {
        if (Math.abs(lat) > 89.9) return null;
        double latitudeDelta = Math.toDegrees(RADIUS_METERS / EARTH_RADIUS);
        double longitudeDelta = latitudeDelta / Math.cos(Math.toRadians(lat));
        double south = lat - latitudeDelta;
        double north = lat + latitudeDelta;
        double west = lon - longitudeDelta;
        double east = lon + longitudeDelta;
        if (west < -180) {
            return nearer(search(key, lat, lon, south, west + 360, north, 180, current),
                    search(key, lat, lon, south, -180, north, east, current));
        }
        if (east > 180) {
            return nearer(search(key, lat, lon, south, west, north, 180, current),
                    search(key, lat, lon, south, -180, north, east - 360, current));
        }
        return search(key, lat, lon, south, west, north, east, current);
    }

    private static Match search(String key, double lat, double lon, double south, double west, double north,
                                double east, BooleanSupplier current) throws IOException {
        String box = String.format(Locale.US, "%.7f,%.7f,%.7f,%.7f", south, west, north, east);
        Match match = null;
        for (int page = 0; page < MAX_PAGES && current.getAsBoolean(); page++) {
            JSONArray rows = request(key, box, page * PAGE_SIZE);
            match = nearer(match, nearest(rows, lat, lon));
            if (rows.length() < PAGE_SIZE || match != null && match.distance == 0) break;
        }
        return match;
    }

    static Match nearest(JSONArray rows, double lat, double lon) {
        Match best = null;
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null || !"LTE".equalsIgnoreCase(row.optString("radio"))) continue;
            double cellLat = row.optDouble("lat");
            double cellLon = row.optDouble("lon");
            if (!Double.isFinite(cellLat) || !Double.isFinite(cellLon) || Math.abs(cellLat) > 90
                    || Math.abs(cellLon) > 180) continue;
            double distance = distance(lat, lon, cellLat, cellLon);
            if (distance > RADIUS_METERS || best != null && distance > best.distance) continue;
            try {
                int mcc = row.getInt("mcc");
                Object mnc = row.get("mnc");
                int pci = row.optInt("pci", -1);
                SystemCellProfile profile = new SystemCellProfile(String.format(Locale.US, "%03d", mcc),
                        mobileNetwork(mnc, mcc), row.getInt("cellid"),
                        row.optInt("lac", row.optInt("tac", -1)), pci >= 0 && pci <= 503 ? pci : UNKNOWN, UNKNOWN);
                best = nearer(best, new Match(profile, distance, row.optInt("samples", 0)));
            } catch (JSONException | IllegalArgumentException invalidCell) {
                // Ignore incomplete or out-of-range records.
            }
        }
        return best;
    }

    private static String mobileNetwork(Object value, int mcc) {
        String code = value.toString();
        if (!code.matches("[0-9]{1,3}")) throw new IllegalArgumentException("Invalid MNC");
        if (value instanceof String && code.length() >= 2) return code;
        // Area responses may encode MNC as a number, losing leading zeros.
        boolean threeDigits = mcc == 302 || mcc >= 310 && mcc <= 316 || mcc == 334 || mcc == 338
                || mcc == 342 || mcc == 344 || mcc == 346 || mcc == 348 || mcc == 365 || mcc == 366
                || mcc == 376 || mcc == 708 || mcc == 722 || mcc == 732 || mcc == 750;
        return String.format(Locale.US, threeDigits ? "%03d" : "%02d", Integer.parseInt(code));
    }

    private static Match nearer(Match first, Match second) {
        if (first == null) return second;
        if (second == null) return first;
        return second.distance < first.distance || second.distance == first.distance && second.samples > first.samples
                ? second : first;
    }

    private static double distance(double lat, double lon, double cellLat, double cellLon) {
        double dLat = Math.toRadians(cellLat - lat) / 2;
        double dLon = Math.toRadians(cellLon - lon) / 2;
        double square = Math.sin(dLat) * Math.sin(dLat) + Math.sin(dLon) * Math.sin(dLon)
                * Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(cellLat));
        return 2 * EARTH_RADIUS * Math.asin(Math.sqrt(Math.min(1, square)));
    }

    private static JSONArray request(String key, String box, int offset) throws IOException {
        URL url = new URL("https://opencellid.org/cell/getInArea?key="
                + URLEncoder.encode(key, "UTF-8") + "&BBOX=" + box
                + "&radio=LTE&format=json&limit=" + PAGE_SIZE + "&offset=" + offset);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "DismissTag/" + BuildConfig.VERSION_NAME);
            int status = connection.getResponseCode();
            if (status == 401 || status == 403) throw new Unavailable("OpenCellID Key 未通过验证。");
            if (status == 429) throw new Unavailable("OpenCellID 查询额度已用完。");
            if (status != 200) throw new Unavailable("OpenCellID 暂不可用（HTTP " + status + "）。");
            try (InputStreamReader reader = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
                char[] buffer = new char[4096];
                StringBuilder body = new StringBuilder();
                for (int size; (size = reader.read(buffer)) != -1; ) {
                    body.append(buffer, 0, size);
                    if (body.length() > 256 * 1024) throw new Unavailable("OpenCellID 返回的数据过大。");
                }
                JSONObject data = new JSONObject(body.toString());
                if (data.optInt("code") == 1) return new JSONArray();
                return data.getJSONArray("cells");
            } catch (JSONException invalid) {
                throw new Unavailable("OpenCellID 返回了无法读取的数据。");
            }
        } finally {
            connection.disconnect();
        }
    }
}
