package pl.astra.client.runtime;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cienka warstwa dostępu do klienta Minecraft po nazwach intermediary.
 *
 * Mod nie kompiluje się przeciw grze (tylko stuby), więc każde wywołanie idzie
 * przez refleksję i jest w 100% defensywne: brak metody = brak funkcji, nigdy
 * crash gry.
 */
public final class AstraClient {
    private static final double FULLBRIGHT_GAMMA = 1.0;
    private static Method getInstance;
    private static Method setScreen;
    private static Method textLiteral;
    private static boolean textFactoryResolved;
    private static final Map<String, Object> FONT_STYLES = new HashMap<>();
    private static final Map<Class<?>, Method> TEXT_STYLE_SETTERS = new HashMap<>();
    private static Object fontIdentifier;
    private static boolean fontIdentifierResolved;
    private static Field playerField;
    private static Field screenField;
    private static Field runDirField;
    private static Field textRendererField;
    private static Field optionsField;
    private static Field gammaField;
    private static Field gammaValueField;
    private static boolean screenResolved;
    private static boolean playerResolved;
    private static boolean runDirResolved;
    private static boolean optionsResolved;
    private static boolean gammaResolved;
    private static boolean gammaValueResolved;
    private static long armorCacheAt;
    private static int[] armorCache = {-1, -1, -1, -1};

    private AstraClient() {
    }

    // ------------------------------------------------------------------ klient

    public static Object minecraft() {
        if (getInstance == null) {
            Class<?> client = classOrNull("net.minecraft.class_310");
            if (client != null) {
                getInstance = findMethod(client, "method_1551", 0);
                if (getInstance == null || !Modifier.isStatic(getInstance.getModifiers())) {
                    for (Method method : client.getMethods()) {
                        if (Modifier.isStatic(method.getModifiers()) && method.getParameterCount() == 0
                            && method.getReturnType() == client) {
                            getInstance = method;
                            break;
                        }
                    }
                }
                if (getInstance != null) {
                    try {
                        getInstance.setAccessible(true);
                    } catch (RuntimeException ignored) {
                    }
                }
            }
        }
        if (getInstance == null) {
            return null;
        }
        try {
            return getInstance.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    private static void resolveScreenField() {
        if (screenResolved) {
            return;
        }
        screenResolved = true;
        Object minecraft = minecraft();
        Class<?> screenClass = classOrNull("net.minecraft.class_437");
        if (minecraft == null || screenClass == null) {
            return;
        }
        Field exact = findField(minecraft.getClass(), "field_1755");
        if (exact != null && screenClass.isAssignableFrom(exact.getType())) {
            screenField = exact;
            return;
        }
        for (Field field : allFields(minecraft.getClass())) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            if (screenClass.isAssignableFrom(field.getType())) {
                screenField = field;
                break;
            }
        }
        if (screenField != null) {
            try {
                screenField.setAccessible(true);
            } catch (RuntimeException ignored) {
            }
        }
    }

    public static Object currentScreen() {
        resolveScreenField();
        Object minecraft = minecraft();
        if (minecraft == null || screenField == null) {
            return null;
        }
        try {
            return screenField.get(minecraft);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    public static boolean isAstraMenuOpen() {
        return currentScreen() instanceof AstraMenuScreen;
    }

    public static void openMenu() {
        Object minecraft = minecraft();
        if (minecraft == null) {
            return;
        }
        if (isAstraMenuOpen()) {
            setScreen(minecraft, null);
            return;
        }
        // Nie porywamy innych ekranów (ekwipunek, czat, pauza) — menu otwiera
        // się tylko "z gry", jak w klientach typu Feather.
        try {
            if (currentScreen() != null) {
                return;
            }
        } catch (Throwable ignored) {
            return;
        }
        Object screen = AstraMenuScreen.create();
        if (screen != null) {
            setScreen(minecraft, screen);
        }
    }

    public static void toggleHud() {
        try {
            AstraConfig.set("hud", !AstraConfig.get("hud", true));
        } catch (Throwable ignored) {
        }
    }

    public static void setScreen(Object minecraft, Object screen) {
        if (minecraft == null) {
            return;
        }
        if (setScreen == null) {
            Class<?> screenClass = classOrNull("net.minecraft.class_437");
            setScreen = findMethod(minecraft.getClass(), "method_1507", 1);
            if (setScreen == null) {
                setScreen = findMethod(minecraft.getClass(), "method_1504", 1);
            }
            if (setScreen == null && screenClass != null) {
                for (Method method : minecraft.getClass().getMethods()) {
                    if (method.getParameterCount() != 1 || Modifier.isStatic(method.getModifiers())) {
                        continue;
                    }
                    if (method.getParameterTypes()[0] == screenClass) {
                        setScreen = method;
                        break;
                    }
                }
            }
            if (setScreen != null) {
                try {
                    setScreen.setAccessible(true);
                } catch (RuntimeException ignored) {
                }
            }
        }
        if (setScreen == null) {
            return;
        }
        try {
            setScreen.invoke(minecraft, screen);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    // ------------------------------------------------------------------ gracz

    private static void resolvePlayerField() {
        if (playerResolved) {
            return;
        }
        playerResolved = true;
        Object minecraft = minecraft();
        if (minecraft == null) {
            return;
        }
        Field exact = findField(minecraft.getClass(), "field_1724");
        if (exact != null) {
            playerField = exact;
        } else {
            for (Field field : allFields(minecraft.getClass())) {
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                if (field.getType().getName().equals("net.minecraft.class_746")) {
                    playerField = field;
                    break;
                }
            }
        }
        if (playerField != null) {
            try {
                playerField.setAccessible(true);
            } catch (RuntimeException ignored) {
            }
        }
    }

    public static Object player() {
        resolvePlayerField();
        Object minecraft = minecraft();
        if (minecraft == null || playerField == null) {
            return null;
        }
        try {
            return playerField.get(minecraft);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    public static double[] playerPosition() {
        Object player = player();
        if (player == null) {
            return null;
        }
        Double x = invokeDouble(player, "method_23317");
        Double y = invokeDouble(player, "method_23318");
        Double z = invokeDouble(player, "method_23319");
        if (x == null || y == null || z == null) {
            return null;
        }
        return new double[] {x, y, z};
    }

    public static String playerDirection() {
        Object player = player();
        if (player == null) return null;
        Object yawValue = invoke(player, "method_36454");
        if (!(yawValue instanceof Number)) yawValue = invoke(player, "getYaw");
        if (!(yawValue instanceof Number yawNumber)) return null;
        float yaw = yawNumber.floatValue();
        int sector = Math.round(yaw / 90f);
        float offset = yaw - sector * 90f;
        String[] directions = {"S", "W", "N", "E"};
        return directions[Math.floorMod(sector, directions.length)] + " " + Math.round(offset) + "°";
    }

    /**
     * Ping w milisekundach albo -1, gdy wersja nie pozwala go odczytać.
     *
     * Ścieżka zweryfikowana na mapowaniach 1.21.11:
     * Minecraft.getNetworkHandler (method_1562) → PlayerListEntry
     * przez UUID (handler.method_2871) → getLatency (method_2959).
     */
    public static int playerPing() {
        Object minecraft = minecraft();
        Object player = player();
        if (minecraft == null || player == null) {
            return -1;
        }
        Object handler = invoke(minecraft, "method_1562");
        if (handler == null) {
            return -1;
        }
        Object uuidText = invoke(player, "method_5845");
        if (!(uuidText instanceof String raw) || raw.isEmpty()) {
            return -1;
        }
        Method entryMethod = findMethod(handler.getClass(), "method_2871", 1);
        if (entryMethod == null) {
            return -1;
        }
        try {
            java.util.UUID uuid = java.util.UUID.fromString(raw);
            entryMethod.setAccessible(true);
            Object entry = entryMethod.invoke(handler, uuid);
            Integer latency = invokeInt(entry, "method_2959");
            return latency == null ? -1 : Math.max(0, latency);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return -1;
        }
    }

    /**
     * Adres aktualnego serwera albo null w singleplayerze.
     * Minecraft.getCurrentServerEntry (method_1558) → ServerInfo.address
     * (field_3761), zweryfikowane na intermediary 1.21.1 i 1.21.11.
     */
    public static String serverAddress() {
        Object minecraft = minecraft();
        if (minecraft == null) return null;
        Object entry = invoke(minecraft, "method_1558");
        if (entry == null) return null;
        Field address = findField(entry.getClass(), "field_3761");
        if (address == null) return null;
        try {
            address.setAccessible(true);
            Object value = address.get(entry);
            return value instanceof String text && !text.isBlank() ? text : null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    /**
     * Trwałość pancerza w kolejności: buty, nogi, klatka, hełm. Odczyt jest
     * odświeżany kilka razy na sekundę, żeby nie skanować refleksją każdej klatki.
     */
    public static int[] armorDurability() {
        long now = System.nanoTime();
        if (now - armorCacheAt < 120_000_000L) {
            return armorCache.clone();
        }
        armorCacheAt = now;
        int[] result = {-1, -1, -1, -1};
        Object player = player();
        if (player == null) {
            armorCache = result;
            return result.clone();
        }

        Object armor = invoke(player, "method_5661");
        if (!(armor instanceof Iterable<?>)) armor = invoke(player, "getArmorItems");
        if (!(armor instanceof Iterable<?>)) armor = invoke(player, "method_56674");
        if (armor instanceof Iterable<?> items) {
            int fallbackSlot = 0;
            for (Object stack : items) {
                int currentFallback = fallbackSlot++;
                if (stack == null) continue;
                Integer maximum = invokeInt(stack, "method_7936");
                if (maximum == null) maximum = invokeInt(stack, "getMaxDamage");
                Integer damage = invokeInt(stack, "method_7919");
                if (damage == null) damage = invokeInt(stack, "getDamage");
                if (maximum == null || maximum <= 0 || damage == null) continue;

                int slot = armorSlot(stack, currentFallback);
                int remaining = Math.max(0, maximum - damage);
                result[slot] = Math.max(0, Math.min(100, Math.round(remaining * 100f / maximum)));
            }
        }
        armorCache = result;
        return result.clone();
    }

    private static int armorSlot(Object stack, int fallback) {
        Object item = invoke(stack, "method_7909");
        String name = String.valueOf(item).toLowerCase();
        if (name.contains("_boots")) return 0;
        if (name.contains("_leggings")) return 1;
        if (name.contains("_chestplate")) return 2;
        if (name.contains("_helmet")) return 3;
        return Math.max(0, Math.min(3, fallback));
    }

    /** Ustawia jasność tylko w kliencie i przy wyłączeniu przywraca poprzednią gamma. */
    public static void syncFullbright() {
        try {
            Object options = options();
            Double currentValue = readGamma(options);
            if (currentValue == null) return;
            double current = Double.isFinite(currentValue)
                ? Math.max(0.0, Math.min(FULLBRIGHT_GAMMA, currentValue))
                : FULLBRIGHT_GAMMA;
            if (Math.abs(currentValue - current) > 0.0001) writeGamma(options, current);

            boolean enabled = AstraConfig.get("visual.fullbright", false);
            boolean saved = AstraConfig.get("visual.fullbright.saved", false);
            if (enabled) {
                if (!saved) {
                    AstraConfig.set("visual.fullbright.gamma", current);
                    AstraConfig.set("visual.fullbright.saved", true);
                }
                if (Math.abs(current - FULLBRIGHT_GAMMA) > 0.0001) writeGamma(options, FULLBRIGHT_GAMMA);
            } else if (saved) {
                writeGamma(options, AstraConfig.get("visual.fullbright.gamma", 1.0));
                AstraConfig.set("visual.fullbright.saved", false);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Przywraca zapisaną jasność przed zamknięciem gry, żeby nie utrwalić pełnej jasności w options.txt. */
    public static void restoreFullbright() {
        try {
            if (!AstraConfig.get("visual.fullbright.saved", false)) return;
            Object options = options();
            writeGamma(options, AstraConfig.get("visual.fullbright.gamma", 1.0));
            AstraConfig.set("visual.fullbright.saved", false);
        } catch (Throwable ignored) {
        }
    }

    private static Object options() {
        Object minecraft = minecraft();
        if (minecraft == null) return null;
        if (!optionsResolved) {
            optionsResolved = true;
            Class<?> optionsClass = classOrNull("net.minecraft.class_315");
            if (optionsClass != null) {
                for (Field field : allFields(minecraft.getClass())) {
                    if (!Modifier.isStatic(field.getModifiers()) && optionsClass.isAssignableFrom(field.getType())) {
                        optionsField = field;
                        break;
                    }
                }
                if (optionsField != null) {
                    try { optionsField.setAccessible(true); } catch (RuntimeException ignored) { }
                }
            }
        }
        if (optionsField == null) return null;
        try { return optionsField.get(minecraft); } catch (ReflectiveOperationException | RuntimeException ignored) { return null; }
    }

    public static Object gameOptions() {
        return options();
    }

    private static Field gammaField(Class<?> type) {
        if (!gammaResolved) {
            gammaResolved = true;
            for (String name : new String[] {"field_1840", "field_1841", "gamma"}) {
                Field candidate = findField(type, name);
                if (candidate != null) {
                    gammaField = candidate;
                    break;
                }
            }
            if (gammaField != null) {
                try { gammaField.setAccessible(true); } catch (RuntimeException ignored) { }
            }
        }
        return gammaField;
    }

    private static Double readGamma(Object options) {
        if (options == null) return null;
        Field field = gammaField(options.getClass());
        if (field == null) return null;
        try {
            Object option = field.get(options);
            if (option instanceof Number number) return number.doubleValue();
            Object value = invoke(option, "method_41753");
            if (value == null) value = invoke(option, "getValue");
            return value instanceof Number number ? number.doubleValue() : null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    private static void writeGamma(Object options, double value) {
        if (options == null) return;
        // Minecraft's Brightness option is constrained to the slider's 0–1 range.
        // Clamp persisted values too, so a previous invalid Fullbright value is repaired.
        value = Double.isFinite(value) ? Math.max(0.0, Math.min(FULLBRIGHT_GAMMA, value)) : FULLBRIGHT_GAMMA;
        Field field = gammaField(options.getClass());
        if (field == null) return;
        try {
            Object option = field.get(options);
            if (field.getType() == double.class) {
                field.setDouble(options, value);
                return;
            }
            if (option == null) return;

            Method setter = findMethod(option.getClass(), "method_41748", 1);
            if (setter == null) setter = findMethod(option.getClass(), "setValue", 1);
            if (setter != null) {
                try { setter.setAccessible(true); setter.invoke(option, value); } catch (ReflectiveOperationException | RuntimeException ignored) { }
            }

            Field rawValue = gammaValueField(option.getClass());
            if (rawValue != null) rawValue.set(option, value);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    private static Field gammaValueField(Class<?> type) {
        if (!gammaValueResolved) {
            gammaValueResolved = true;
            gammaValueField = findField(type, "field_37868");
            if (gammaValueField == null) gammaValueField = findField(type, "value");
            if (gammaValueField == null) {
                for (Field candidate : allFields(type)) {
                    if (!Modifier.isStatic(candidate.getModifiers()) && !Modifier.isFinal(candidate.getModifiers())
                        && candidate.getType() == Object.class) {
                        gammaValueField = candidate;
                        break;
                    }
                }
            }
            if (gammaValueField != null) {
                try { gammaValueField.setAccessible(true); } catch (RuntimeException ignored) { }
            }
        }
        return gammaValueField;
    }

    // ----------------------------------------------------- wejście (rekordy)

    /** Kod GLFW klawisza z rekordu KeyInput (komponent comp_4795 / key). */
    public static int keyOf(Object keyInput) {
        if (keyInput == null) {
            return -1;
        }
        for (String name : new String[] {"comp_4795", "key"}) {
            Field field = findField(keyInput.getClass(), name);
            if (field != null && field.getType() == int.class) {
                try {
                    field.setAccessible(true);
                    return field.getInt(keyInput);
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
            for (Method method : keyInput.getClass().getMethods()) {
                if (method.getParameterCount() != 0 || method.getReturnType() != int.class) {
                    continue;
                }
                if (!method.getName().equals(name)) {
                    continue;
                }
                try {
                    method.setAccessible(true);
                    Object value = method.invoke(keyInput);
                    if (value instanceof Integer number) {
                        return number;
                    }
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
        }
        return -1;
    }

    /** X kliknięcia z rekordu Click (comp_4798 / x). */
    public static double clickX(Object click) {
        return clickNumber(click, "comp_4798", "x");
    }

    /** Y kliknięcia z rekordu Click (comp_4799 / y). */
    public static double clickY(Object click) {
        return clickNumber(click, "comp_4799", "y");
    }

    /** Numer przycisku myszy (0 = lewy); -1 gdy nieznany. */
    public static int clickButton(Object click) {
        if (click == null) {
            return -1;
        }
        Integer button = invokeInt(click, "method_74245");
        if (button == null) {
            button = invokeInt(click, "button");
        }
        return button == null ? -1 : button;
    }

    private static double clickNumber(Object click, String... names) {
        if (click == null) {
            return Double.NaN;
        }
        for (String name : names) {
            Field field = findField(click.getClass(), name);
            if (field != null && field.getType() == double.class) {
                try {
                    field.setAccessible(true);
                    return field.getDouble(click);
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
            for (Method method : click.getClass().getMethods()) {
                if (method.getParameterCount() != 0 || method.getReturnType() != double.class) {
                    continue;
                }
                if (!method.getName().equals(name)) {
                    continue;
                }
                try {
                    method.setAccessible(true);
                    Object value = method.invoke(click);
                    if (value instanceof Double number) {
                        return number;
                    }
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
        }
        return Double.NaN;
    }

    // ------------------------------------------------------------------ teksty

    /** Tworzy komponent tekstowy (`Text.literal`), potrzebny w konstruktorze Screen. */
    public static net.minecraft.class_2561 text(String value) {
        return text(value, AstraTheme.FONT_REGULAR);
    }

    public static net.minecraft.class_2561 text(String value, String fontId) {
        if (!textFactoryResolved) {
            textFactoryResolved = true;
            Class<?> textClass = classOrNull("net.minecraft.class_2561");
            if (textClass != null) {
                Method fallback = null;
                Method noArg = null;
                for (Method method : textClass.getMethods()) {
                    if (!Modifier.isStatic(method.getModifiers()) || method.getReturnType() != textClass) {
                        continue;
                    }
                    Class<?>[] params = method.getParameterTypes();
                    if (params.length == 1 && params[0] == String.class) {
                        if (method.getName().equals("method_43470")) {
                            textLiteral = method;
                            break;
                        }
                        if (fallback == null) {
                            fallback = method;
                        }
                    } else if (params.length == 0 && noArg == null) {
                        noArg = method;
                    }
                }
                if (textLiteral == null) {
                    textLiteral = fallback != null ? fallback : noArg;
                }
                if (textLiteral != null) {
                    try {
                        textLiteral.setAccessible(true);
                    } catch (RuntimeException ignored) {
                    }
                }
            }
        }
        if (textLiteral == null) {
            return null;
        }
        try {
            Object result = textLiteral.getParameterCount() == 0
                ? textLiteral.invoke(null)
                : textLiteral.invoke(null, value == null ? "" : value);
            if (result != null && fontId != null) applyFont(result, fontId);
            return (net.minecraft.class_2561) result;
        } catch (RuntimeException | ReflectiveOperationException ignored) {
            return null;
        }
    }

    private static synchronized void applyFont(Object text, String fontId) {
        Object style = FONT_STYLES.get(fontId);
        Class<?> styleClass = classOrNull("net.minecraft.class_2583");
        if (style == null && styleClass != null) {
            Object identifier = identifier(fontId);
            if (identifier == null) return;
            Object source = identifier;
            Class<?> modernFont = classOrNull("net.minecraft.class_11719$class_11721");
            if (modernFont != null) {
                for (java.lang.reflect.Constructor<?> constructor : modernFont.getDeclaredConstructors()) {
                    Class<?>[] types = constructor.getParameterTypes();
                    if (types.length != 1 || !types[0].isInstance(identifier)) continue;
                    try {
                        constructor.setAccessible(true);
                        source = constructor.newInstance(identifier);
                    } catch (ReflectiveOperationException | RuntimeException ignored) {
                        source = identifier;
                    }
                    break;
                }
            }

            Object base = null;
            for (Field field : allFields(styleClass)) {
                if (!Modifier.isStatic(field.getModifiers()) || !styleClass.isAssignableFrom(field.getType())) continue;
                if (!field.getName().equals("field_24360") && !field.getName().equals("EMPTY")) continue;
                base = readField(field, null);
                if (base != null) break;
            }
            if (base == null) return;
            for (Method method : styleClass.getMethods()) {
                if (!method.getName().equals("method_27704") && !method.getName().equals("withFont")) continue;
                if (method.getParameterCount() != 1 || !method.getParameterTypes()[0].isInstance(source)) continue;
                try {
                    method.setAccessible(true);
                    style = method.invoke(base, source);
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    style = null;
                }
                if (style != null) break;
            }
            if (style != null) FONT_STYLES.put(fontId, style);
        }
        if (style == null) return;
        Method setStyle = TEXT_STYLE_SETTERS.get(text.getClass());
        if (setStyle == null) {
            setStyle = findMethod(text.getClass(), "method_10862", 1);
            if (setStyle == null) setStyle = findMethod(text.getClass(), "setStyle", 1);
            if (setStyle != null) TEXT_STYLE_SETTERS.put(text.getClass(), setStyle);
        }
        if (setStyle != null && setStyle.getParameterTypes()[0].isInstance(style)) {
            try {
                setStyle.setAccessible(true);
                setStyle.invoke(text, style);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
    }

    private static synchronized Object identifier(String value) {
        Class<?> identifierClass = classOrNull("net.minecraft.class_2960");
        if (identifierClass == null) return null;
        if (AstraTheme.FONT_REGULAR.equals(value) && fontIdentifierResolved) return fontIdentifier;
        Object result = null;
        for (String methodName : new String[] {"method_60654", "method_29177", "tryParse", "parse"}) {
            Method method = findMethod(identifierClass, methodName, 1);
            if (method == null || !Modifier.isStatic(method.getModifiers())
                || method.getParameterTypes()[0] != String.class) continue;
            try {
                method.setAccessible(true);
                result = method.invoke(null, value);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                result = null;
            }
            if (result != null) break;
        }
        if (result == null) {
            int colon = value.indexOf(':');
            if (colon <= 0) return null;
            try {
                java.lang.reflect.Constructor<?> constructor = identifierClass.getDeclaredConstructor(String.class, String.class);
                constructor.setAccessible(true);
                result = constructor.newInstance(value.substring(0, colon), value.substring(colon + 1));
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                return null;
            }
        }
        if (AstraTheme.FONT_REGULAR.equals(value)) {
            fontIdentifier = result;
            fontIdentifierResolved = true;
        }
        return result;
    }

    // ------------------------------------------------------------------ system

    public static java.io.File runDirectory() {
        if (!runDirResolved) {
            runDirResolved = true;
            Object minecraft = minecraft();
            if (minecraft != null) {
                Field exact = findField(minecraft.getClass(), "field_1697");
                if (exact != null && exact.getType() == java.io.File.class) {
                    runDirField = exact;
                } else {
                    for (Field field : allFields(minecraft.getClass())) {
                        if (Modifier.isStatic(field.getModifiers())) {
                            continue;
                        }
                        if (field.getType() == java.io.File.class) {
                            runDirField = field;
                            break;
                        }
                    }
                }
                if (runDirField != null) {
                    try {
                        runDirField.setAccessible(true);
                    } catch (RuntimeException ignored) {
                    }
                }
            }
        }
        if (runDirField != null) {
            Object minecraft = minecraft();
            if (minecraft != null) {
                try {
                    Object value = runDirField.get(minecraft);
                    if (value instanceof java.io.File file) {
                        return file;
                    }
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
        }
        return new java.io.File(System.getProperty("user.dir", "."));
    }

    // ------------------------------------------------------------------ helpery

    public static Class<?> classOrNull(String name) {
        try {
            return Class.forName(name);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static List<Field> allFields(Class<?> type) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            try {
                java.util.Collections.addAll(fields, current.getDeclaredFields());
            } catch (Throwable ignored) {
            }
        }
        return fields;
    }

    public static Field findField(Class<?> type, String name) {
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
            }
        }
        return null;
    }

    public static Method findMethod(Class<?> type, String name, int parameterCount) {
        try {
            for (Method method : type.getMethods()) {
                if (method.getName().equals(name) && method.getParameterCount() == parameterCount) {
                    return method;
                }
            }
        } catch (Throwable ignored) {
        }
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            try {
                for (Method method : current.getDeclaredMethods()) {
                    if (method.getName().equals(name) && method.getParameterCount() == parameterCount) {
                        return method;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    public static Object invoke(Object target, String name) {
        Method method = findMethod(target.getClass(), name, 0);
        if (method == null) {
            return null;
        }
        try {
            method.setAccessible(true);
            return method.invoke(target);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    private static Object invokeWith(Object target, Method method, Object argument) {
        try {
            method.setAccessible(true);
            return method.invoke(target, argument);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    public static Double invokeDouble(Object target, String name) {
        Method method = findMethod(target.getClass(), name, 0);
        if (method == null || method.getReturnType() != double.class) {
            return null;
        }
        try {
            method.setAccessible(true);
            return (Double) method.invoke(target);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    public static Integer invokeInt(Object target, String name) {
        Method method = findMethod(target.getClass(), name, 0);
        if (method == null || method.getReturnType() != int.class) {
            return null;
        }
        try {
            method.setAccessible(true);
            return (Integer) method.invoke(target);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    private static Object fieldValue(Object target, String name) {
        Field field = findField(target.getClass(), name);
        return field == null ? null : readField(field, target);
    }

    private static Object readField(Field field, Object target) {
        try {
            field.setAccessible(true);
            return field.get(target);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }
}
