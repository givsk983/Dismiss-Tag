package io.github.appprivacyprofile;

import android.content.SharedPreferences;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class ProfileTemplates {
    static final String PREFERENCES = "profile_templates";
    static final ProfileTemplates EMPTY = new ProfileTemplates(Collections.emptyMap());
    private static final String TEMPLATE = "template.";
    private static final String NAME = ".name";
    private static final String APP = "app.";
    private static final String DEVICE = "device.";

    private final Map<String, ?> values;

    ProfileTemplates(Map<String, ?> values) {
        this.values = values;
    }

    private static String prefix(String id) {
        return TEMPLATE + id + ".";
    }

    static String newId() {
        return UUID.randomUUID().toString();
    }

    String name(String id) {
        return Profile.string(values, TEMPLATE + id + NAME);
    }

    Map<String, String> names() {
        Map<String, String> result = new HashMap<>();
        for (String key : values.keySet()) {
            if (key.startsWith(TEMPLATE) && key.endsWith(NAME)) {
                result.put(key.substring(TEMPLATE.length(), key.length() - NAME.length()),
                        Profile.string(values, key));
            }
        }
        return result;
    }

    String assignedTo(String packageName) {
        String id = Profile.string(values, APP + packageName);
        return name(id).isEmpty() ? "" : id;
    }

    Set<String> assignedApps() {
        Set<String> result = new HashSet<>();
        for (String key : values.keySet()) {
            if (key.startsWith(APP)) result.add(key.substring(APP.length()));
        }
        return result;
    }

    Set<String> members(String id) {
        Set<String> result = assignedApps();
        result.removeIf(packageName -> !id.equals(assignedTo(packageName)));
        return result;
    }

    boolean enabled(String id) {
        return Profile.flag(values, prefix(id) + Profile.KEY_ENABLED);
    }

    Profile read(String id) {
        return Profile.read(values, prefix(id), "");
    }

    Profile effectiveProfile(String packageName, SharedPreferences individual) {
        String id = assignedTo(packageName);
        if (id.isEmpty()) return Profile.read(individual);

        String deviceId = individual.getString("device_id", "");
        if (!deviceId.matches("[0-9a-f]{16}")) deviceId = Profile.string(values, DEVICE + packageName);
        return Profile.read(values, prefix(id), deviceId);
    }

    static final class Store {
        private final Supplier<SharedPreferences> openPreferences;
        private SharedPreferences preferences;
        private ProfileTemplates confirmed;
        private boolean restoreBeforeWrite;

        Store(Supplier<SharedPreferences> openPreferences) {
            this.openPreferences = openPreferences;
        }

        synchronized ProfileTemplates snapshot() {
            if (confirmed == null) {
                preferences = openPreferences.get();
                confirmed = new ProfileTemplates(preferences.getAll());
            }
            return confirmed;
        }

        synchronized boolean save(String id, String name, Profile profile) {
            String cleanName = name.trim();
            if (cleanName.isEmpty() || cleanName.length() > 40) {
                throw new IllegalArgumentException("请输入 1 至 40 个字符的模板名称。");
            }
            for (Map.Entry<String, String> entry : snapshot().names().entrySet()) {
                if (!entry.getKey().equals(id) && entry.getValue().equalsIgnoreCase(cleanName)) {
                    throw new IllegalArgumentException("此模板名称已存在。");
                }
            }
            return commit(editor -> {
                editor.putString(TEMPLATE + id + NAME, cleanName);
                profile.write(editor, prefix(id));
            });
        }

        synchronized boolean assign(String id, Set<String> packages) {
            ProfileTemplates current = snapshot();
            if (current.name(id).isEmpty()) throw new IllegalArgumentException("此模板已不存在。");
            Set<String> removed = current.members(id);
            removed.removeAll(packages);
            return commit(editor -> {
                for (String packageName : removed) editor.remove(APP + packageName);
                for (String packageName : packages) {
                    if (!Profile.isTargetPackage(packageName) || id.equals(current.assignedTo(packageName))) continue;
                    editor.putString(APP + packageName, id);
                    if (!current.values.containsKey(DEVICE + packageName)) {
                        editor.putString(DEVICE + packageName, Profile.newDeviceId());
                    }
                }
            });
        }

        synchronized boolean delete(String id) {
            ProfileTemplates current = snapshot();
            return commit(editor -> {
                for (String key : current.values.keySet()) {
                    if (key.startsWith(prefix(id))) editor.remove(key);
                }
                for (String packageName : current.members(id)) editor.remove(APP + packageName);
            });
        }

        private boolean commit(Consumer<SharedPreferences.Editor> changes) {
            SharedPreferences.Editor editor = preferences.edit();
            if (restoreBeforeWrite) {
                // libxposed updates its local cache before confirming the remote write.
                editor.clear();
                confirmed.values.forEach((key, value) -> {
                    if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
                    else editor.putString(key, (String) value);
                });
            }
            changes.accept(editor);
            restoreBeforeWrite = true;
            if (!editor.commit()) return false;
            confirmed = new ProfileTemplates(preferences.getAll());
            restoreBeforeWrite = false;
            return true;
        }
    }
}
