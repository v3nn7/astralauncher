package pl.astra.client.runtime;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Ustawienia Astra Client trzymane obok profilu gry
 * (`<profil>/astra-client.properties`), bez żadnych zależności.
 */
public final class AstraConfig {
    private static final String FILE_NAME = "astra-client.properties";
    private static final Map<String, String> VALUES = new LinkedHashMap<>();
    private static final String[] PROFILE_SETTINGS = {
        "hud", "hud.fps", "hud.coords", "hud.direction", "hud.armor", "hud.clock", "hud.memory",
        "hud.ping", "hud.hint", "hud.position", "hud.custom", "hud.x", "hud.y", "hud.scale",
        "hud.snap", "visual.fullbright", "visual.hideSplash"
    };
    private static boolean loaded;
    private static boolean dirty;
    private static long lastSave = 0L;

    private AstraConfig() {
    }

    public static synchronized boolean get(String key, boolean fallback) {
        load();
        String value = VALUES.get(key);
        if (value == null) {
            return fallback;
        }
        return "true".equalsIgnoreCase(value) || "1".equals(value);
    }

    public static synchronized int get(String key, int fallback) {
        load();
        String value = VALUES.get(key);
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    public static synchronized double get(String key, double fallback) {
        load();
        String value = VALUES.get(key);
        if (value == null) {
            return fallback;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    public static synchronized void set(String key, boolean value) {
        load();
        setRaw(key, Boolean.toString(value));
    }

    public static synchronized void set(String key, int value) {
        load();
        setRaw(key, Integer.toString(value));
    }

    public static synchronized void set(String key, double value) {
        load();
        setRaw(key, Double.toString(value));
    }

    public static synchronized void set(String key, String value) {
        load();
        setRaw(key, value == null ? "" : value);
    }

    /** Updates a live drag/slider value in memory and lets the caller flush it once at the end. */
    public static synchronized void setDeferred(String key, boolean value) {
        load();
        setRaw(key, Boolean.toString(value), false);
    }

    public static synchronized void setDeferred(String key, int value) {
        load();
        setRaw(key, Integer.toString(value), false);
    }

    public static synchronized void setDeferred(String key, double value) {
        load();
        setRaw(key, Double.toString(value), false);
    }

    private static void setRaw(String key, String value) {
        setRaw(key, value, true);
    }

    private static void setRaw(String key, String value, boolean saveImmediately) {
        String snapshotKey = null;
        if (!key.startsWith("profile.") && isProfileSetting(key)) {
            snapshotKey = profilePrefix(activeProfile()) + key;
        }
        boolean changed = !value.equals(VALUES.get(key))
            || (snapshotKey != null && !value.equals(VALUES.get(snapshotKey)));
        if (!changed) return;
        VALUES.put(key, value);
        if (snapshotKey != null) VALUES.put(snapshotKey, value);
        dirty = true;
        if (saveImmediately) saveIfNeeded();
    }

    public static synchronized String activeProfile() {
        load();
        return VALUES.getOrDefault("profile.active", "Default");
    }

    public static synchronized List<String> profiles() {
        load();
        String encoded = VALUES.getOrDefault("profile.list", "Default,Minimal,Competitive");
        List<String> result = new ArrayList<>();
        for (String item : encoded.split(",")) {
            String name = item.trim();
            if (!name.isEmpty() && !result.contains(name)) result.add(name);
        }
        return result;
    }

    public static synchronized boolean activateProfile(String name) {
        load();
        if (name == null || !profiles().contains(name)) return false;
        String current = activeProfile();
        for (String key : PROFILE_SETTINGS) {
            String currentValue = VALUES.get(key);
            if (currentValue != null) VALUES.put(profilePrefix(current) + key, currentValue);
        }
        for (String key : PROFILE_SETTINGS) {
            String value = VALUES.get(profilePrefix(name) + key);
            VALUES.put(key, value == null ? settingDefault(key, name) : value);
        }
        VALUES.put("profile.active", name);
        dirty = true;
        save();
        return true;
    }

    public static synchronized boolean createProfile(String requestedName) {
        load();
        if (requestedName == null) return false;
        String name = requestedName.trim();
        if (name.length() < 2 || name.length() > 24 || name.contains(",")) return false;
        for (int i = 0; i < name.length(); i++) {
            char character = name.charAt(i);
            if (!Character.isLetterOrDigit(character) && character != ' ' && character != '_' && character != '-') return false;
        }
        List<String> available = profiles();
        if (available.size() >= 8 || available.stream().anyMatch(item -> item.equalsIgnoreCase(name))) return false;
        for (String existing : available) if (profilePrefix(existing).equals(profilePrefix(name))) return false;
        available.add(name);
        VALUES.put("profile.list", String.join(",", available));
        for (String key : PROFILE_SETTINGS) {
            String currentValue = VALUES.getOrDefault(key, settingDefault(key, "Default"));
            VALUES.put(profilePrefix(name) + key, currentValue);
        }
        VALUES.put("profile.active", name);
        dirty = true;
        save();
        return true;
    }

    public static synchronized void flush() {
        if (dirty) {
            save();
        }
    }

    private static File file() {
        try {
            return new File(AstraClient.runDirectory(), FILE_NAME);
        } catch (Throwable ignored) {
            return new File(FILE_NAME);
        }
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        File target = file();
        if (!target.isFile()) {
            initializeProfiles();
            return;
        }
        try {
            for (String line : Files.readAllLines(target.toPath(), StandardCharsets.UTF_8)) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) {
                    continue;
                }
                int separator = trimmed.indexOf('=');
                if (separator <= 0) {
                    continue;
                }
                String key = trimmed.substring(0, separator).trim();
                String value = trimmed.substring(separator + 1).trim();
                if (!key.isEmpty()) {
                    VALUES.put(key, value);
                }
            }
        } catch (IOException | RuntimeException ignored) {
        }
        boolean removedLegacyRealmsToggle = VALUES.remove("visual.hideRealms") != null;
        removedLegacyRealmsToggle |= VALUES.keySet().removeIf(key ->
            key.startsWith("profile.") && key.endsWith(".visual.hideRealms"));
        initializeProfiles();
        if (removedLegacyRealmsToggle) {
            dirty = true;
            save();
        }
    }

    private static void initializeProfiles() {
        List<String> names = new ArrayList<>();
        String currentList = VALUES.getOrDefault("profile.list", "Default,Minimal,Competitive");
        for (String item : currentList.split(",")) {
            String name = item.trim();
            if (!name.isEmpty() && !names.contains(name)) names.add(name);
        }
        for (String standard : new String[] {"Default", "Minimal", "Competitive"}) {
            if (!names.contains(standard)) names.add(standard);
        }
        VALUES.put("profile.list", String.join(",", names));

        String active = VALUES.getOrDefault("profile.active", "Default");
        if (!names.contains(active)) active = "Default";
        for (String name : names) {
            boolean hasSnapshot = false;
            for (String key : PROFILE_SETTINGS) hasSnapshot |= VALUES.containsKey(profilePrefix(name) + key);
            for (String key : PROFILE_SETTINGS) {
                String snapshotKey = profilePrefix(name) + key;
                if (VALUES.containsKey(snapshotKey)) continue;
                String value = name.equals("Default") && VALUES.containsKey(key)
                    ? VALUES.get(key) : settingDefault(key, name);
                VALUES.put(snapshotKey, value);
            }
            if (!hasSnapshot && name.equals(active)) {
                for (String key : PROFILE_SETTINGS) {
                    VALUES.put(profilePrefix(name) + key, VALUES.getOrDefault(key, settingDefault(key, name)));
                }
            }
        }
        VALUES.put("profile.active", active);
        for (String key : PROFILE_SETTINGS) {
            VALUES.put(key, VALUES.getOrDefault(profilePrefix(active) + key, settingDefault(key, active)));
        }
    }

    private static boolean isProfileSetting(String key) {
        for (String candidate : PROFILE_SETTINGS) if (candidate.equals(key)) return true;
        return false;
    }

    private static String profilePrefix(String name) {
        return "profile." + name.toLowerCase(java.util.Locale.ROOT).replace(' ', '_') + ".";
    }

    private static String settingDefault(String key, String profile) {
        if (key.equals("hud.scale")) return "1.0";
        if (key.equals("hud.position") || key.equals("hud.x") || key.equals("hud.y")) return "0";
        if (key.equals("hud.custom")) return "false";
        if (key.equals("hud.snap")) return "true";
        if (key.startsWith("visual.")) return "false";
        if (profile.equals("Minimal") || profile.equals("Competitive")) {
            if (key.equals("hud.clock") || key.equals("hud.memory") || key.equals("hud.ping") || key.equals("hud.hint")) return "false";
            if (profile.equals("Minimal") && key.equals("hud.direction")) return "false";
        }
        return "true";
    }

    private static void saveIfNeeded() {
        // Plik jest malutki, a przełączenie zdarza się raz na klik — zapisujemy
        // od razu, żeby ostatnia zmiana nie przepadła przy wyjściu z gry.
        save();
    }

    private static synchronized void save() {
        File target = file();
        StringBuilder builder = new StringBuilder();
        builder.append("# Astra Client — ustawienia (edytuj w grze: Prawy Shift)\n");
        for (Map.Entry<String, String> entry : VALUES.entrySet()) {
            builder.append(entry.getKey()).append('=').append(entry.getValue()).append('\n');
        }
        try {
            File parent = target.getParentFile();
            if (parent != null && !parent.isDirectory()) {
                //noinspection ResultOfMethodCallIgnored
                parent.mkdirs();
            }
            Files.write(target.toPath(), builder.toString().getBytes(StandardCharsets.UTF_8));
            dirty = false;
            lastSave = System.currentTimeMillis();
        } catch (IOException | RuntimeException ignored) {
        }
    }
}
