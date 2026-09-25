package pl.astra.client.runtime;

import java.util.ArrayList;
import java.util.List;

/** Mała kolejka powiadomień o zmianach wprowadzonych przez gracza. */
public final class AstraNotifications {
    private static final List<Entry> QUEUE = new ArrayList<>();

    public record Entry(String title, String detail, int color, long expiresAt) {
    }

    private AstraNotifications() {
    }

    public static synchronized void show(String title, String detail, int color) {
        long now = System.currentTimeMillis();
        QUEUE.removeIf(entry -> entry.expiresAt() <= now);
        QUEUE.add(0, new Entry(title, detail, color, now + 2600));
        while (QUEUE.size() > 3) QUEUE.remove(QUEUE.size() - 1);
    }

    public static synchronized List<Entry> active() {
        long now = System.currentTimeMillis();
        QUEUE.removeIf(entry -> entry.expiresAt() <= now);
        return List.copyOf(QUEUE);
    }
}
