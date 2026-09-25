package pl.astra.client.runtime;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Small bounded easing cache used for hover and focus feedback. */
public final class AstraMotion {
    private static final Map<String, Float> VALUES = new HashMap<>();
    // Per-id timestamps: many ids are eased in the same frame, so a shared
    // clock would hand every id after the first a near-zero delta.
    private static final Map<String, Long> UPDATED = new HashMap<>();
    private static volatile boolean reducedMotion;

    private AstraMotion() {
    }

    public static void setReducedMotion(boolean enabled) {
        reducedMotion = enabled;
    }

    public static synchronized float toward(String id, boolean active) {
        if (reducedMotion) {
            VALUES.put(id, active ? 1f : 0f);
            return active ? 1f : 0f;
        }
        long now = System.nanoTime();
        Long previous = UPDATED.put(id, now);
        float delta = previous == null ? 1f : Math.min(0.12f, Math.max(0.001f, (now - previous) / 1_000_000_000f));
        float current = VALUES.getOrDefault(id, 0f);
        float target = active ? 1f : 0f;
        float blend = 1f - (float) Math.exp(-delta / 0.115f);
        float next = current + (target - current) * blend;
        if (Math.abs(target - next) < 0.012f) next = target;
        VALUES.put(id, next);
        if (VALUES.size() > 160) {
            Iterator<Map.Entry<String, Float>> iterator = VALUES.entrySet().iterator();
            while (VALUES.size() > 120 && iterator.hasNext()) {
                Map.Entry<String, Float> entry = iterator.next();
                if (entry.getValue() < 0.015f) {
                    UPDATED.remove(entry.getKey());
                    iterator.remove();
                }
            }
        }
        return next;
    }
}
