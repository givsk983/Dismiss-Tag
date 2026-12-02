package io.github.appprivacyprofile;
import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Standalone regression checks; compile with android.jar, run without a device. */
public final class SimProfileChecks {
    static void check(boolean condition) { if (!condition) throw new AssertionError(); }
    static void rejects(Map<String, String> values) {
        try { new SimProfile(values); throw new AssertionError("Accepted invalid data"); }
        catch (IllegalArgumentException expected) { }
    }
    public static void main(String[] args) {
        SimProfile empty = new SimProfile(Map.of());
        check(empty.operator(CarrierProfile.US).equals("310260"));
        check(empty.get("imsi").isEmpty());
        SimProfile custom = new SimProfile(Map.of("name", "Test Carrier", "operator", "00101",
                "iso", "US", "imsi", "001010123456789", "iccid", "8900101234567890123",
                "number", "+12025550123", "gid1", "0a", "gid2", "FF"));
        custom.validate(CarrierProfile.US);
        check(custom.mcc(CarrierProfile.US).equals("001"));
        check(custom.mnc(CarrierProfile.US).equals("01"));
        check(custom.country(CarrierProfile.US).equals("us"));
        check(SimProfile.regionConflicts(Map.of(), CarrierProfile.US).isEmpty());
        check(SimProfile.regionConflicts(Map.of("name", " T-Mobile ", "operator", "310260", "iso", "US",
                "imsi", "310260123456789"), CarrierProfile.US).isEmpty());
        Map<String, String> draft = new HashMap<>(custom.values);
        List<String> conflicts = SimProfile.regionConflicts(draft, CarrierProfile.JP);
        check(conflicts.equals(List.of("name", "operator", "iso", "imsi")));
        check(draft.equals(custom.values));
        conflicts.forEach(draft::remove);
        SimProfile preset = new SimProfile(draft);
        preset.validate(CarrierProfile.JP);
        for (String key : List.of("iccid", "number", "gid1", "gid2")) {
            check(preset.get(key).equals(custom.get(key)));
        }
        check(SimProfile.regionConflicts(Map.of("imsi", "440101234567890", "iso", "US"),
                CarrierProfile.JP).equals(List.of("iso")));
        rejects(Map.of("operator", "1234"));
        rejects(Map.of("imsi", "123"));
        rejects(Map.of("iccid", "invalid"));
        rejects(Map.of("number", "+123 456"));
        rejects(Map.of("gid1", "ZZ"));
        rejects(Map.of("iso", "USA"));
        rejects(Map.of("name", "x".repeat(65)));
        try { new SimProfile(Map.of("imsi", "440100123456789")).validate(CarrierProfile.US);
            throw new AssertionError("Accepted inconsistent IMSI");
        } catch (IllegalArgumentException expected) { }
        Map<String, Object> storage = new HashMap<>();
        SharedPreferences.Editor editor = (SharedPreferences.Editor) Proxy.newProxyInstance(
                SimProfileChecks.class.getClassLoader(), new Class<?>[]{SharedPreferences.Editor.class},
                (proxy, method, arguments) -> {
                    if (method.getName().startsWith("put")) { storage.put((String) arguments[0], arguments[1]); return proxy; }
                    if (method.getName().equals("commit")) return true;
                    return null;
                });
        SharedPreferences prefs = (SharedPreferences) Proxy.newProxyInstance(
                SimProfileChecks.class.getClassLoader(), new Class<?>[]{SharedPreferences.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "edit" -> editor;
                    case "getAll" -> new HashMap<>(storage);
                    default -> storage.getOrDefault((String) arguments[0], arguments[1]);
                });
        Profile profile = new Profile(true, true, "us", "", "", false, false, "");
        profile.sim = custom;
        check(profile.save(prefs));
        Profile restored = Profile.read(prefs);
        check(restored.sim.values.equals(custom.values));
        check(restored.enabled && restored.maskSim);
        storage.clear();
        check(Profile.read(prefs).sim.get("iccid").isEmpty());
        storage.put("enabled", true);
        storage.put("mask_location", true);
        storage.put("latitude", "invalid old latitude");
        storage.put("longitude", "999");
        check(!Profile.read(prefs).applies());
        check(!Profile.read(prefs).protectLocation);
        Profile locationPrivacy = new Profile(true, false, "", "", "", false, false, true, "");
        check(locationPrivacy.save(prefs));
        check(Profile.read(prefs).protectLocation && Profile.read(prefs).applies());
        storage.put("enabled", false);
        check(!Profile.read(prefs).applies());
        storage.put("enabled", true);
        storage.remove("protect_location");
        storage.put("language", "en-US");
        check(Profile.read(prefs).applies());
        System.out.println("PASS: SIM validation, preset conflicts, persistence, and legacy location ignored");
    }
}
