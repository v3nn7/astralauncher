package pl.astra.client.runtime;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Astra Client 0.5.1 — warstwa kompatybilności dla ekranu tytułowego.
 *
 * Jeden jar działa na 1.20.x / 1.21.x / 26.x, więc celowo używamy nazw
 * intermediary + refleksji z fallbackiem. Żadna zmiana kosmetyczna nie może
 * wywalić startu gry — każda metoda jest defensywna i cicha.
 *
 * Co robi mod:
 * - podmienia panoramę i logo (assetami),
 * - usuwa żółty splash i przycisk Realms,
 * - porządkuje 4 główne przyciski w równej kolumnie,
 * - dokleja subtelny akcent Astra (linia + animowany suwak wyjścia),
 * - podmienia tytuł okna na "Astra Launcher &lt;wersja&gt;",
 * - dodaje HUD i menu konfiguracji pod Prawym Shiftem.
 */
public final class AstraRuntime {
    public static final String ASTRA_VERSION = "0.4.8";

    private static final String[] TEXT_METHODS = {"method_25369", "getMessage", "getText"};
    private static final String[] X_METHODS = {"method_46426", "getX"};
    private static final String[] Y_METHODS = {"method_46427", "getY"};
    private static final String[] WIDTH_METHODS = {"method_25368", "getWidth"};
    private static final String[] HEIGHT_METHODS = {"method_25364", "getHeight"};
    private static final String[] SET_X_METHODS = {"method_46421", "setX"};
    private static final String[] SET_Y_METHODS = {"method_46419", "setY"};
    private static final String[] SET_WIDTH_METHODS = {"method_25358", "setWidth"};
    private static final String[] SET_HEIGHT_METHODS = {"method_53533", "setHeight"};

    private static final String[] SPLASH_FIELDS = {"field_2586", "splashText", "splash"};
    private static final String[] SCREEN_W_FIELDS = {"field_22789", "width"};
    private static final String[] SCREEN_H_FIELDS = {"field_22790", "height"};

    // Przygaszona paleta dopasowana do standardowego, ciemnego interfejsu gry.
    private static final int ACCENT_IDLE = 0xff899188;
    private static final int ACCENT_HOVER = 0xffbbc0b8;
    private static final int EXIT_IDLE = 0xff8d7d7c;
    private static final int EXIT_HOVER = 0xffb49a98;
    private static final int TRACK_BG = 0x506d756d;
    private static final int TRACK_BG_EXIT = 0x506f5f5e;

    private static final Set<Object> TITLE_BUTTONS =
        Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<Class<?>, Method> CHILDREN_CACHE = new ConcurrentHashMap<>();

    private static volatile long lastArrangeNanos = 0L;
    private static volatile int tickCounter = 0;

    private AstraRuntime() {
    }

    /** Po zbudowaniu widgetów: usuń Realms i wyrównaj kolumnę. */
    public static void decorate(Object screen) {
        arrangeTitleScreen(screen, true);
    }

    /** Co tick: ponawia układ, gdy wersja gry dodaje widgety z opóźnieniem. */
    public static void animate(Object screen) {
        if (screen == null) {
            return;
        }
        tickCounter++;

        // Ciężkie porządkowanie co ~10 ticków, nie co klatkę.
        long now = System.nanoTime();
        if (now - lastArrangeNanos > 160_000_000L || tickCounter % 10 == 0) {
            arrangeTitleScreen(screen, false);
            lastArrangeNanos = now;
        }

    }

    public static boolean isRealmWidget(Object widget) {
        return isRealm(textOf(widget));
    }

    public static void hideWidget(Object widget) {
        if (widget == null) {
            return;
        }
        for (Field field : allFields(widget.getClass())) {
            if (field.getType() != boolean.class || Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            try {
                field.setAccessible(true);
                field.setBoolean(widget, false);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        setIntField(widget, "field_22759", 0);
    }

    /** Nakładka rysowana na końcu renderu każdego przycisku tytułowego. */
    public static void drawButtonOverlay(Object widget, Object graphics, int mouseX, int mouseY) {
        if (graphics == null || !TITLE_BUTTONS.contains(widget)) {
            return;
        }
        String text = textOf(widget);
        if (text.isBlank() || isRealm(text)) {
            return;
        }

        Integer x = invokeInt(widget, X_METHODS);
        Integer y = invokeInt(widget, Y_METHODS);
        Integer width = invokeInt(widget, WIDTH_METHODS);
        Integer height = invokeInt(widget, HEIGHT_METHODS);
        if (x == null || y == null || width == null || height == null || width <= 0 || height <= 0) {
            x = firstIntField(widget, "field_22760");
            y = firstIntField(widget, "field_22761");
            width = firstIntField(widget, "field_22758");
            height = firstIntField(widget, "field_22759");
        }
        if (x == null || y == null || width == null || height == null || width <= 0 || height <= 0) {
            return;
        }

        boolean exit = isExit(text);
        boolean hovered = mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
        int lineY = y + Math.max(2, height - 4);

        // Jedna cienka, stonowana linia zamiast poświaty i przesuwanych efektów.
        fill(graphics, x + 6, lineY, x + Math.max(7, width - 6), lineY + 1,
            exit ? TRACK_BG_EXIT : TRACK_BG);
        if (hovered) {
            int accent = exit ? EXIT_HOVER : ACCENT_HOVER;
            fill(graphics, x + 6, lineY, x + Math.max(7, width - 6), lineY + 1, accent);
        } else if (exit) {
            fill(graphics, x + 6, lineY, x + Math.max(7, width - 6), lineY + 1, EXIT_IDLE & 0x66ffffff);
        } else {
            fill(graphics, x + 6, lineY, x + Math.max(7, width - 6), lineY + 1, ACCENT_IDLE & 0x66ffffff);
        }
    }

    // ------------------------------------------------------------------ układ

    private static void arrangeTitleScreen(Object screen, boolean force) {
        if (screen == null) {
            return;
        }
        List<Object> children = screenWidgets(screen);
        if (children.isEmpty()) {
            removeRealmWidgetsFromFields(screen);
            return;
        }

        Object singleplayer = null;
        Object multiplayer = null;
        Object options = null;
        Object quit = null;

        for (Object widget : new ArrayList<>(children)) {
            String text = textOf(widget);
            if (text.isBlank()) {
                continue;
            }
            if (isRealm(text)) {
                removeWidget(screen, children, widget);
                continue;
            }
            String normalized = text.toLowerCase();
            if (singleplayer == null && (normalized.contains("singleplayer")
                || normalized.contains("single player") || normalized.contains("jeden gracz")
                || normalized.contains("gra jednoosobowa"))) {
                singleplayer = widget;
            } else if (multiplayer == null && (normalized.contains("multiplayer")
                || normalized.contains("wieloosob") || normalized.contains("gra wieloosobowa"))) {
                multiplayer = widget;
            } else if (options == null && isOptions(text)) {
                options = widget;
            } else if (quit == null && isExit(text)) {
                quit = widget;
            }
        }

        // Nie wywracaj ekranu, gdy wersji jeszcze nie znamy (np. ładowanie online).
        // Wyrównaj to, co jest, ale pełny layout rób dopiero dla kompletu.
        Integer screenWidth = firstIntField(screen, SCREEN_W_FIELDS);
        Integer screenHeight = firstIntField(screen, SCREEN_H_FIELDS);
        int width = screenWidth == null || screenWidth <= 0 ? 960 : screenWidth;
        int height = screenHeight == null || screenHeight <= 0 ? 540 : screenHeight;

        Object[] actions = {singleplayer, multiplayer, options, quit};
        int found = 0;
        for (Object o : actions) {
            if (o != null) {
                found++;
            }
        }
        if (found == 0) {
            return;
        }
        // Bez wymiarów ekranu nie przesuwamy — tylko czyścimy Realms.
        if (screenWidth == null || screenHeight == null) {
            return;
        }

        int buttonWidth = Math.min(220, Math.max(120, Math.min(width - 48, 200)));
        int buttonHeight = 20;
        int x = (width - buttonWidth) / 2;
        // Kolumna wyśrodkowana pionowo z miejscem na logo + stopkę Astry.
        int columnH = found * 24 + 28;
        int firstY = Math.max(80, (height - columnH) / 2 + 42);

        if (AstraConfig.get("visual.centerButtons", true)) {
            int row = 0;
            for (int i = 0; i < actions.length; i++) {
                Object widget = actions[i];
                if (widget == null) {
                    continue;
                }
                TITLE_BUTTONS.add(widget);
                boolean isQuit = i == 3;
                int y = isQuit ? Math.max(firstY + row * 24, height - 44) : firstY + row * 24;
                setPosition(widget, x, y);
                setWidth(widget, buttonWidth);
                setInt(widget, SET_HEIGHT_METHODS, buttonHeight);
                row++;
            }
        } else {
            for (Object widget : actions) {
                if (widget != null) {
                    TITLE_BUTTONS.add(widget);
                }
            }
        }

        // Realms jest trwale wyłączone; nie ma ustawienia przywracającego przycisk.
        for (Object widget : new ArrayList<>(children)) {
            if (isRealmWidget(widget)) {
                removeWidget(screen, children, widget);
            }
        }
        if (!force) {
            removeRealmWidgetsFromFields(screen);
        }
    }

    /**
     * Bezpieczna kosmetyka ekranu tytułowego wywoływana z
     * Screen.renderWithTooltip (class_437/method_47413).
     *
     * ROBIMY TYLKO DWIE RZECZY: gasimy splash i chowamy widgety Realms.
     * Nie przesuwamy ani nie skalujemy żadnych przycisków — układ ekranu
     * tytułowego pozostaje w 100% vanilla.
     */
    public static void applyTitleCosmetics(Object screen) {
        if (screen == null) {
            return;
        }
        Class<?> titleScreen = AstraClient.classOrNull("net.minecraft.class_442");
        if (titleScreen == null || !titleScreen.isInstance(screen)) {
            return;
        }

        beforeTitleRender(screen);

        List<Object> children = screenWidgets(screen);
        for (Object widget : new ArrayList<>(children)) {
            if (isRealmWidget(widget)) {
                removeWidget(screen, children, widget);
            }
        }
        removeRealmWidgetsFromFields(screen);
    }

    public static void beforeTitleRender(Object screen) {
        if (screen == null || !AstraConfig.get("visual.hideSplash", true)) {
            return;
        }
        for (String fieldName : SPLASH_FIELDS) {
            Field splash = findField(screen.getClass(), fieldName);
            if (splash == null || splash.getType().isPrimitive()) {
                continue;
            }
            try {
                splash.setAccessible(true);
                splash.set(screen, null);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
    }

    private static boolean isOptions(String text) {
        String normalized = text.toLowerCase();
        return normalized.contains("option") || normalized.contains("ustawien")
            || normalized.contains("ustawie");
    }

    private static boolean isRealm(String text) {
        String normalized = text.toLowerCase();
        return normalized.contains("realm") || normalized.contains("realms");
    }

    private static boolean isExit(String text) {
        String normalized = text.toLowerCase();
        return normalized.contains("quit") || normalized.contains("exit")
            || normalized.contains("wyj") || normalized.contains("menu.quit");
    }

    // ------------------------------------------------------------- refleksja

    private static List<Object> screenWidgets(Object screen) {
        Method cached = CHILDREN_CACHE.get(screen.getClass());
        if (cached == null) {
            cached = findMethod(screen.getClass(), "method_25396", 0);
            if (cached != null) {
                CHILDREN_CACHE.put(screen.getClass(), cached);
            }
        }
        if (cached != null) {
            try {
                cached.setAccessible(true);
                Object value = cached.invoke(screen);
                if (value instanceof List<?> items) {
                    @SuppressWarnings("unchecked")
                    List<Object> cast = (List<Object>) items;
                    return cast;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        List<List<Object>> fields = listFields(screen);
        return fields.isEmpty() ? new ArrayList<>() : fields.get(0);
    }

    private static void removeRealmWidgetsFromFields(Object screen) {
        for (List<Object> list : listFields(screen)) {
            for (Object widget : new ArrayList<>(list)) {
                if (isRealmWidget(widget)) {
                    hideWidget(widget);
                    removeFromList(list, widget);
                }
            }
        }
    }

    private static void removeWidget(Object screen, List<Object> children, Object widget) {
        hideWidget(widget);
        removeFromList(children, widget);
        for (List<Object> list : listFields(screen)) {
            if (list != children) {
                removeFromList(list, widget);
            }
        }
    }

    private static void removeFromList(List<Object> list, Object widget) {
        try {
            list.remove(widget);
        } catch (UnsupportedOperationException ignored) {
        } catch (RuntimeException ignored) {
        }
    }

    private static void setPosition(Object widget, int x, int y) {
        setInt(widget, SET_X_METHODS, x);
        setInt(widget, SET_Y_METHODS, y);
    }

    private static void setWidth(Object widget, int width) {
        setInt(widget, SET_WIDTH_METHODS, width);
    }

    private static void fill(Object graphics, int left, int top, int right, int bottom, int color) {
        AstraDraw.fill(graphics, left, top, right, bottom, color);
    }

    private static String textOf(Object widget) {
        if (widget == null) {
            return "";
        }
        for (String methodName : TEXT_METHODS) {
            Method method = findMethod(widget.getClass(), methodName, 0);
            if (method == null) {
                continue;
            }
            try {
                method.setAccessible(true);
                String value = readableString(method.invoke(widget));
                if (!value.isBlank()) {
                    return value;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        // Fallback: tylko pola tekstowe, żeby nie złapać losowego obiektu.
        for (Field field : allFields(widget.getClass())) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            Class<?> type = field.getType();
            if (type != String.class && !CharSequence.class.isAssignableFrom(type)) {
                continue;
            }
            try {
                field.setAccessible(true);
                String value = readableString(field.get(widget));
                if (!value.isBlank()) {
                    return value;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        // Ostatnia szansa: komponent Text (getString()).
        for (Field field : allFields(widget.getClass())) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            try {
                field.setAccessible(true);
                String value = readableString(field.get(widget));
                if (!value.isBlank() && value.length() < 120) {
                    return value;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return "";
    }

    private static String readableString(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof CharSequence sequence) {
            return sequence.toString();
        }
        // In Minecraft 1.21.9+, method_10851 is getContent() and returns
        // TextContent, while older releases used intermediary names differently.
        // Accept only actual String getters, then try the cross-version fallback.
        for (String methodName : new String[] {"method_10851", "getString"}) {
            Method getter = findMethod(value.getClass(), methodName, 0);
            if (getter == null || getter.getReturnType() != String.class) {
                continue;
            }
            try {
                getter.setAccessible(true);
                Object out = getter.invoke(value);
                if (out != null && !String.valueOf(out).isBlank()) {
                    return String.valueOf(out);
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        for (String methodName : new String[] {"method_10858", "asTruncatedString"}) {
            Method getter = findMethod(value.getClass(), methodName, 1);
            if (getter == null || getter.getReturnType() != String.class
                || getter.getParameterTypes()[0] != int.class) {
                continue;
            }
            try {
                getter.setAccessible(true);
                Object out = getter.invoke(value, 32767);
                if (out != null && !String.valueOf(out).isBlank()) {
                    return String.valueOf(out);
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return "";
    }

    private static List<List<Object>> listFields(Object value) {
        List<List<Object>> result = new ArrayList<>();
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Field field : allFields(value.getClass())) {
            if (!List.class.isAssignableFrom(field.getType()) || Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            try {
                field.setAccessible(true);
                Object list = field.get(value);
                if (list instanceof List<?> items && seen.add(items)) {
                    @SuppressWarnings("unchecked")
                    List<Object> cast = (List<Object>) items;
                    result.add(cast);
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return result;
    }

    private static Integer invokeInt(Object value, String[] methodNames) {
        for (String methodName : methodNames) {
            Method method = findMethod(value.getClass(), methodName, 0);
            if (method == null || method.getReturnType() != int.class) {
                continue;
            }
            try {
                method.setAccessible(true);
                return (Integer) method.invoke(value);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return null;
    }

    private static void setInt(Object value, String[] methodNames, int number) {
        for (String methodName : methodNames) {
            Method method = findMethod(value.getClass(), methodName, 1);
            if (method == null || method.getParameterTypes()[0] != int.class) {
                continue;
            }
            try {
                method.setAccessible(true);
                method.invoke(value, number);
                return;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
    }

    private static Integer firstIntField(Object value, String... names) {
        for (String name : names) {
            Integer result = intFieldOrNull(value, name);
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    private static void setIntField(Object value, String name, int number) {
        Field field = findField(value.getClass(), name);
        if (field == null || field.getType() != int.class || Modifier.isFinal(field.getModifiers())) {
            return;
        }
        try {
            field.setAccessible(true);
            field.setInt(value, number);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    private static Integer intFieldOrNull(Object value, String name) {
        Field field = findField(value.getClass(), name);
        if (field == null || field.getType() != int.class) {
            return null;
        }
        try {
            field.setAccessible(true);
            return field.getInt(value);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
            }
        }
        return null;
    }

    private static Method findMethod(Class<?> type, String name, int parameterCount) {
        try {
            for (Method method : type.getMethods()) {
                if (method.getName().equals(name) && method.getParameterCount() == parameterCount) {
                    return method;
                }
            }
        } catch (SecurityException ignored) {
        }
        for (Method method : allMethods(type)) {
            if (method.getName().equals(name) && method.getParameterCount() == parameterCount) {
                return method;
            }
        }
        return null;
    }

    private static List<Field> allFields(Class<?> type) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            Collections.addAll(fields, current.getDeclaredFields());
        }
        return fields;
    }

    private static List<Method> allMethods(Class<?> type) {
        List<Method> methods = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            Collections.addAll(methods, current.getDeclaredMethods());
        }
        return methods;
    }

    private static boolean allInts(Class<?>[] types) {
        for (Class<?> type : types) {
            if (type != int.class) {
                return false;
            }
        }
        return true;
    }
}
