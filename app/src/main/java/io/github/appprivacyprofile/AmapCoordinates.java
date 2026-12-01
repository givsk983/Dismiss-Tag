package io.github.appprivacyprofile;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.IOException;
import java.util.Locale;

final class AmapCoordinates {
    private static final double RADIUS = 6378245;
    private static final double ECCENTRICITY = 0.006693421622965943;
    private static volatile double[][] region;

    static double[] parse(String value) {
        String[] parts = value.trim().split("[,，]", -1);
        if (parts.length != 2) throw new IllegalArgumentException("请输入「经度,纬度」。");
        Profile.validateCoordinate(parts[0].trim(), 180, "经度");
        Profile.validateCoordinate(parts[1].trim(), 90, "纬度");
        return new double[] { Double.parseDouble(parts[0].trim()), Double.parseDouble(parts[1].trim()) };
    }

    static String decimal(double value) {
        return String.format(Locale.US, "%.6f", value);
    }

    static double[] toAmap(Context context, double lon, double lat) throws IOException, JSONException {
        return inRegion(context, lon, lat) ? offset(lon, lat) : new double[] {lon, lat};
    }

    static double[] toWgs84(Context context, double lon, double lat) throws IOException, JSONException {
        if (!inRegion(context, lon, lat)) return new double[] {lon, lat};
        double wgsLon = lon;
        double wgsLat = lat;
        // Invert the local offset by correcting the forward error at the estimated point.
        for (int i = 0; i < 4; i++) {
            double[] projected = offset(wgsLon, wgsLat);
            wgsLon -= projected[0] - lon;
            wgsLat -= projected[1] - lat;
        }
        return new double[] {wgsLon, wgsLat};
    }

    private static boolean inRegion(Context context, double lon, double lat) throws IOException, JSONException {
        if (lon < 73 || lon > 135.1 || lat < 17 || lat > 54) return false;
        double[][] rings = region;
        if (rings == null) {
            JSONArray polygons = new JSONArray(MapPicker.readAsset(context, "gcj_region.json"));
            rings = new double[polygons.length()][];
            for (int i = 0; i < rings.length; i++) {
                JSONArray polygon = polygons.getJSONArray(i);
                double[] ring = new double[polygon.length() * 2];
                for (int j = 0; j < polygon.length(); j++) {
                    JSONArray point = polygon.getJSONArray(j);
                    ring[2 * j] = point.getDouble(0);
                    ring[2 * j + 1] = point.getDouble(1);
                }
                rings[i] = ring;
            }
            region = rings;
        }
        for (double[] ring : rings) {
            boolean inside = false;
            for (int i = 0, previous = ring.length - 2; i < ring.length; previous = i, i += 2) {
                double yi = ring[i + 1];
                double yj = ring[previous + 1];
                if ((yi > lat) != (yj > lat)
                        && lon < ring[i] + (ring[previous] - ring[i]) * (lat - yi) / (yj - yi)) {
                    inside = !inside;
                }
            }
            if (inside) return true;
        }
        return false;
    }

    private static double[] offset(double lon, double lat) {
        double x = lon - 105;
        double y = lat - 35;
        double base = (20 * Math.sin(6 * x * Math.PI) + 20 * Math.sin(2 * x * Math.PI)) * 2 / 3;
        double latOffset = -100 + 2 * x + 3 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * Math.sqrt(Math.abs(x))
                + base + (20 * Math.sin(y * Math.PI) + 40 * Math.sin(y * Math.PI / 3)) * 2 / 3
                + (160 * Math.sin(y * Math.PI / 12) + 320 * Math.sin(y * Math.PI / 30)) * 2 / 3;
        double lonOffset = 300 + x + 2 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * Math.sqrt(Math.abs(x))
                + base + (20 * Math.sin(x * Math.PI) + 40 * Math.sin(x * Math.PI / 3)) * 2 / 3
                + (150 * Math.sin(x * Math.PI / 12) + 300 * Math.sin(x * Math.PI / 30)) * 2 / 3;
        double radians = Math.toRadians(lat);
        double magic = 1 - ECCENTRICITY * Math.sin(radians) * Math.sin(radians);
        double root = Math.sqrt(magic);
        return new double[] {
                lon + Math.toDegrees(lonOffset * root / (RADIUS * Math.cos(radians))),
                lat + Math.toDegrees(latOffset * magic * root / (RADIUS * (1 - ECCENTRICITY)))
        };
    }
}
