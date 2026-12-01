package io.github.appprivacyprofile;

import android.content.SharedPreferences;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.security.SecureRandom;
import java.util.IllformedLocaleException;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

final class Profile {
    static final String KEY_ENABLED = "enabled";
    private static final Pattern PACKAGE_NAME =
            Pattern.compile("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+");
    private static final Pattern DECIMAL = Pattern.compile("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)");

    SimProfile sim = new SimProfile(java.util.Collections.emptyMap());
    final boolean enabled;
    final boolean maskSim;
    final CarrierProfile carrier;
    final String language;
    final String timeZone;
    final boolean maskFingerprint;
    final boolean maskUsage;
    final boolean protectLocation;
    final String deviceId;
    Profile(boolean enabled, boolean maskSim, String country, String language, String timeZone,
            boolean maskFingerprint, boolean maskUsage, String deviceId) {
        this(enabled, maskSim, country, language, timeZone, maskFingerprint, maskUsage, false, deviceId);
    }

    Profile(boolean enabled, boolean maskSim, String country, String language, String timeZone,
            boolean maskFingerprint, boolean maskUsage, boolean protectLocation, String deviceId) {
        this.enabled = enabled;
        this.maskSim = maskSim;
        this.carrier = CarrierProfile.forCountry(country);
        this.language = normalizeLanguage(language);
        this.timeZone = normalizeTimeZone(timeZone);
        this.maskFingerprint = maskFingerprint;
        this.maskUsage = maskUsage;
        this.protectLocation = protectLocation;
        this.deviceId = deviceId.matches("[0-9a-f]{16}") ? deviceId : "";
    }

    static boolean isTargetPackage(String name) {
        return name != null && name.length() <= 220 && PACKAGE_NAME.matcher(name).matches()
                && !BuildConfig.APPLICATION_ID.equals(name);
    }

    static String preferencesName(String packageName) {
        return "profile_" + packageName;
    }

    static Profile read(SharedPreferences preferences) {
        Map<String, ?> values = preferences.getAll();
        return read(values, "", string(values, "device_id"));
    }

    static Profile read(Map<String, ?> values, String prefix, String deviceId) {
        Profile profile = new Profile(flag(values, prefix + KEY_ENABLED), flag(values, prefix + "mask_sim"),
                string(values, prefix + "country"), string(values, prefix + "language"),
                string(values, prefix + "time_zone"), flag(values, prefix + "mask_fingerprint"),
                flag(values, prefix + "mask_usage"), flag(values, prefix + "protect_location"), deviceId);
        profile.sim = SimProfile.read(values, prefix);
        if (profile.maskSim) profile.sim.validate(profile.carrier);
        return profile;
    }

    static String string(Map<String, ?> values, String key) {
        Object value = values.get(key);
        return value == null ? "" : (String) value;
    }

    static boolean flag(Map<String, ?> values, String key) {
        Object value = values.get(key);
        return value != null && (Boolean) value;
    }

    boolean save(SharedPreferences preferences) {
        SharedPreferences.Editor editor = preferences.edit();
        write(editor, "");
        return editor.putString("device_id", deviceId).commit();
    }

    void write(SharedPreferences.Editor editor, String prefix) {
        if (maskSim) sim.validate(carrier);
        sim.write(editor, prefix);
        editor.putBoolean(prefix + KEY_ENABLED, enabled).putBoolean(prefix + "mask_sim", maskSim)
                .putString(prefix + "country", carrier.country).putString(prefix + "language", language)
                .putString(prefix + "time_zone", timeZone).putBoolean(prefix + "mask_fingerprint", maskFingerprint)
                .putBoolean(prefix + "mask_usage", maskUsage).putBoolean(prefix + "protect_location", protectLocation);
    }

    boolean applies() {
        return enabled && (maskSim || !language.isEmpty() || !timeZone.isEmpty()
                || maskFingerprint || maskUsage || protectLocation);
    }

    static String newDeviceId() {
        return String.format(Locale.ROOT, "%016x", new SecureRandom().nextLong());
    }

    static void validateCoordinate(String text, int limit, String label) {
        if (!DECIMAL.matcher(text).matches()
                || new BigDecimal(text).abs().compareTo(BigDecimal.valueOf(limit)) > 0) {
            throw new IllegalArgumentException(label + "请输入 −" + limit + " 到 " + limit + " 之间的数字。");
        }
    }

    private static String normalizeLanguage(String language) {
        String tag = language.trim().replace('_', '-');
        if (tag.isEmpty()) {
            return "";
        }
        try {
            Locale locale = new Locale.Builder().setLanguageTag(tag).build();
            if (!locale.getLanguage().isEmpty()) {
                return locale.toLanguageTag();
            }
        } catch (IllformedLocaleException ignored) {
            // Display the same message for malformed and language-free tags.
        }
        throw new IllegalArgumentException("请选择有效的语言与地区。");
    }

    private static String normalizeTimeZone(String timeZone) {
        String id = timeZone.trim();
        if (!id.isEmpty() && !ZoneId.getAvailableZoneIds().contains(id)) {
            throw new IllegalArgumentException("请选择有效的时区。");
        }
        return id;
    }
}
