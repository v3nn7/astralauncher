package pl.astra.client.runtime;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Katalog prawdziwych, lokalnych funkcji klienta Astra. */
public final class AstraModules {
    public record Feature(String id, String category, String name, String description,
                          String icon, String setting, boolean defaultValue) {
        public boolean enabled() {
            return AstraConfig.get(setting, defaultValue);
        }

        public boolean matches(String query) {
            if (query == null || query.isBlank()) return true;
            String needle = query.toLowerCase(Locale.ROOT);
            return name.toLowerCase(Locale.ROOT).contains(needle)
                || description.toLowerCase(Locale.ROOT).contains(needle)
                || categoryName(category).toLowerCase(Locale.ROOT).contains(needle)
                || setting.toLowerCase(Locale.ROOT).contains(needle);
        }
    }

    public static final String[] CATEGORIES = {"hud", "render", "interface"};
    public static final String[] CATEGORY_NAMES = {"HUD", "Render", "Interfejs"};
    public static final String[] CATEGORY_ICONS = {"hud", "render", "settings"};

    private static final List<Feature> FEATURES = List.of(
        new Feature("hud", "hud", "Nakładka Astra", "Włącza lub ukrywa cały HUD klienta.", "hud", "hud", true),
        new Feature("fps", "hud", "Licznik FPS", "Aktualna liczba klatek na sekundę.", "dashboard", "hud.fps", true),
        new Feature("coordinates", "hud", "Współrzędne", "Pozycja gracza na osiach X, Y i Z.", "modules", "hud.coords", true),
        new Feature("direction", "hud", "Kierunek", "Strona świata i odchylenie kompasu.", "render", "hud.direction", true),
        new Feature("armor", "hud", "Trwałość zbroi", "Pozostała wytrzymałość noszonych części.", "profiles", "hud.armor", true),
        new Feature("clock", "hud", "Zegar", "Lokalny czas w kompaktowym HUD-zie.", "settings", "hud.clock", true),
        new Feature("memory", "hud", "Pamięć gry", "Użycie pamięci przez proces Minecrafta.", "modules", "hud.memory", false),
        new Feature("ping", "hud", "Ping", "Opóźnienie połączenia z serwerem z paskami sygnału.", "dashboard", "hud.ping", true),
        new Feature("server", "hud", "Adres serwera", "Pokazuje, na jakim serwerze grasz.", "profiles", "hud.server", true),
        new Feature("session", "hud", "Czas sesji", "Jak długo jesteś w bieżącym świecie.", "settings", "hud.session", true),
        new Feature("speed", "hud", "Prędkość", "Prędkość pozioma w blokach na sekundę.", "render", "hud.speed", false),
        new Feature("keystrokes", "hud", "Klawisze (WASD)", "Podświetla wciśnięte klawisze ruchu, myszy i spacji.", "modules", "hud.keystrokes", true),
        new Feature("cps", "hud", "Kliknięcia (CPS)", "Liczba kliknięć na sekundę pod przyciskami myszy.", "dashboard", "hud.cps", true),
        new Feature("hint", "hud", "Skrót menu", "Przypomina o klawiszu otwierającym menu.", "info", "hud.hint", true),
        new Feature("fullbright", "render", "Pełna jasność", "Rozjaśnia obraz klienta; poprzedni poziom wraca po wyłączeniu.", "render", "visual.fullbright", false),
        new Feature("hide-splash", "interface", "Ukryj napis startowy", "Usuwa dodatkowe hasło z ekranu tytułowego.", "close", "visual.hideSplash", false)
    );

    private AstraModules() {
    }

    public static List<Feature> all() {
        return FEATURES;
    }

    public static List<Feature> inCategory(String category, String query) {
        List<Feature> result = new ArrayList<>();
        for (Feature feature : FEATURES) {
            boolean inCategory = category == null || category.equals("all") || feature.category().equals(category)
                || (category.equals("favorites") && AstraConfig.get("ui.favorite." + feature.id(), false));
            if (inCategory
                && feature.matches(query)) result.add(feature);
        }
        return result;
    }

    public static Feature byId(String id) {
        for (Feature feature : FEATURES) if (feature.id().equals(id)) return feature;
        return null;
    }

    public static int enabledCount() {
        int count = 0;
        for (Feature feature : FEATURES) if (feature.enabled()) count++;
        return count;
    }

    public static int enabledCount(String category) {
        int count = 0;
        for (Feature feature : FEATURES) if (feature.category().equals(category) && feature.enabled()) count++;
        return count;
    }

    public static String categoryName(String id) {
        for (int index = 0; index < CATEGORIES.length; index++) {
            if (CATEGORIES[index].equals(id)) return CATEGORY_NAMES[index];
        }
        return "Ogólne";
    }
}
