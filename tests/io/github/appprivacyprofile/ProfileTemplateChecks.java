package io.github.appprivacyprofile;

import android.content.SharedPreferences;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public final class ProfileTemplateChecks {
    public static void main(String[] args) {
        String first = "test.first.app";
        String second = "test.second.app";
        MemoryPreferences individual = new MemoryPreferences();
        Profile independent = new Profile(true, false, "us", "en-US", "", false, false, "0123456789abcdef");
        check(independent.save(individual.prefs), "standalone write");

        MemoryPreferences remote = new MemoryPreferences();
        ProfileTemplates.Store store = new ProfileTemplates.Store(() -> remote.prefs);
        String japan = ProfileTemplates.newId();
        String germany = ProfileTemplates.newId();
        Profile japanese = new Profile(true, true, "jp", "ja-JP", "Asia/Tokyo", true, false, true, "");
        japanese.sim = new SimProfile(Map.of("name", "Shared operator"));
        check(store.save(japan, "Japan", japanese), "create template");
        check(store.assign(japan, Set.of(first, second)), "assign two apps");
        ProfileTemplates current = new ProfileTemplates(remote.getAll());
        Profile effectiveFirst = current.effectiveProfile(first, individual.prefs);
        Profile effectiveSecond = current.effectiveProfile(second, new MemoryPreferences().prefs);
        check(effectiveFirst.language.equals("ja-JP") && effectiveSecond.timeZone.equals("Asia/Tokyo"), "shared fields");
        check(effectiveFirst.sim.get("name").equals("Shared operator"), "shared SIM fields");
        check(effectiveFirst.protectLocation && effectiveSecond.protectLocation, "location privacy shared across members");
        check(effectiveFirst.deviceId.equals(independent.deviceId), "keep existing app identifier");
        check(effectiveSecond.deviceId.matches("[0-9a-f]{16}") && !effectiveSecond.deviceId.equals(effectiveFirst.deviceId),
                "independent identifier for each app");

        Profile german = new Profile(false, false, "de", "de-DE", "Europe/Berlin", false, false, "");
        check(store.save(japan, "Renamed", german), "edit shared profile");
        current = store.snapshot();
        check(current.members(japan).equals(Set.of(first, second)), "editing preserves membership");
        check(!current.effectiveProfile(first, individual.prefs).enabled
                && current.effectiveProfile(second, new MemoryPreferences().prefs).language.equals("de-DE"), "both apps read edit");
        check(store.save(germany, "Germany", german), "another template");
        check(store.assign(germany, Set.of(first)), "switch template");
        check(store.snapshot().members(japan).equals(Set.of(second)), "one template per app");

        remote.failNextCommit = true;
        check(!store.assign(germany, Set.of(first, second)), "reported write failure");
        check(store.snapshot().assignedTo(second).equals(japan), "use last confirmed value after failure");
        check(store.assign(germany, Set.of(first, second)), "retry the same change");
        check(new ProfileTemplates(remote.getAll()).members(germany).equals(Set.of(first, second)), "persisted batch retry");

        check(store.assign(germany, Set.of(second)), "uncheck first app");
        check(store.snapshot().effectiveProfile(first, individual.prefs).language.equals(independent.language), "restore standalone profile");
        check(store.delete(germany), "delete template");
        current = new ProfileTemplates(remote.getAll());
        check(current.assignedTo(second).isEmpty() && current.name(germany).isEmpty(), "delete membership with template");
        check(!current.effectiveProfile(second, new MemoryPreferences().prefs).enabled, "unconfigured app returns to defaults");
        String oldPrefix = "template." + japan + ".";
        current = new ProfileTemplates(Map.of(oldPrefix + "name", "Old location", oldPrefix + "enabled", true,
                oldPrefix + "mask_location", true, oldPrefix + "latitude", "invalid",
                oldPrefix + "longitude", "999", "app." + second, japan));
        check(!current.effectiveProfile(second, new MemoryPreferences().prefs).applies(),
                "old location-only template is inactive");
        System.out.println("PASS: shared templates, reassignment, write retry, legacy location ignored");
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }

    private static final class MemoryPreferences {
        private final Map<String, Object> cache = new HashMap<>();
        private final Map<String, Object> persisted = new HashMap<>();
        boolean failNextCommit;
        final SharedPreferences prefs = (SharedPreferences) Proxy.newProxyInstance(
                ProfileTemplateChecks.class.getClassLoader(), new Class<?>[]{SharedPreferences.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "edit" -> edit();
                    case "getAll" -> new HashMap<>(cache);
                    case "getString" -> cache.getOrDefault(args[0], args[1]);
                    default -> throw new UnsupportedOperationException(method.getName());
                });

        Map<String, Object> getAll() {
            return new HashMap<>(persisted);
        }

        private SharedPreferences.Editor edit() {
            Map<String, Object> staged = new HashMap<>(cache);
            return (SharedPreferences.Editor) Proxy.newProxyInstance(ProfileTemplateChecks.class.getClassLoader(),
                    new Class<?>[]{SharedPreferences.Editor.class}, (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "putString", "putBoolean" -> staged.put((String) args[0], args[1]);
                            case "remove" -> staged.remove(args[0]);
                            case "clear" -> staged.clear();
                            case "commit" -> {
                                cache.clear();
                                cache.putAll(staged);
                                if (failNextCommit) {
                                    failNextCommit = false;
                                    return false;
                                }
                                persisted.clear();
                                persisted.putAll(staged);
                                return true;
                            }
                            default -> throw new UnsupportedOperationException(method.getName());
                        }
                        return proxy;
                    });
        }
    }
}
