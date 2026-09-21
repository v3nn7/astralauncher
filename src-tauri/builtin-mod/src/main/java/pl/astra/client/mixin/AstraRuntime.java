package pl.astra.client.runtime;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Small compatibility layer for the title-screen polish.
 *
 * The launcher ships one client jar for the supported Fabric versions. This
 * class deliberately uses intermediary method names first and reflection as a
 * fallback so cosmetic changes do not stop Minecraft from starting when a
 * widget changes slightly between releases.
 */
public final class AstraRuntime {
    private static final String[] TEXT_METHODS = {"method_25369", "getMessage", "getText"};
    private static final String[] X_METHODS = {"method_46426", "getX"};
    private static final String[] Y_METHODS = {"method_46427", "getY"};
    private static final String[] WIDTH_METHODS = {"method_25368", "getWidth"};
    private static final String[] HEIGHT_METHODS = {"method_25364", "getHeight"};
    private static final String[] ALPHA_METHODS = {"method_25350", "setAlpha"};
    private static final String[] SET_X_METHODS = {"method_46421", "setX"};
    private static final String[] SET_Y_METHODS = {"method_46419", "setY"};
    private static final String[] SET_WIDTH_METHODS = {"method_25358", "setWidth"};
    private static final String[] SET_HEIGHT_METHODS = {"method_53533", "setHeight"};
    private static final Set<Object> TITLE_BUTTONS = Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private AstraRuntime() {
    }

    /**
     * Removes Realms after the vanilla screen has created its children.
     * Keeping this idempotent is intentional: some versions rebuild the
     * selectable list when the online status changes.
     */
    public static void decorate(Object screen) {
        arrangeTitleScreen(screen);
    }

    /**
     * Runs every title-screen tick. Apart from the subtle alpha pulse this is
     * our compatibility retry for versions that add the online widgets late.
     */
    public static void animate(Object screen) {
        if (screen == null) {
            return;
        }

        arrangeTitleScreen(screen);
        double wave = (Math.sin(System.nanoTime() / 420_000_000.0) + 1.0) * 0.05;
        for (List<Object> list : listFields(screen)) {
            for (Object widget : new ArrayList<>(list)) {
                String text = textOf(widget);
                if (text.isBlank() || isRealm(text)) {
                    continue;
                }
                setAlpha(widget, isExit(text) ? 0.92f + (float) wave : 0.96f + (float) wave * 0.5f);
            }
        }
    }

    /** Used by the button mixin to avoid rendering a Realms widget if a
     * version keeps it in a secondary widget collection. */
    public static boolean isRealmWidget(Object widget) {
        return isRealm(textOf(widget));
    }

    public static void hideWidget(Object widget) {
        if (widget == null) {
            return;
        }

        // class_339 has both active and visible flags in current versions.
        // Setting every non-static boolean on this one widget is safe and
        // keeps older intermediary layouts compatible.
        for (Field field : allFields(widget.getClass())) {
            if (field.getType() != boolean.class || Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            try {
                field.setAccessible(true);
                field.setBoolean(widget, false);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Hiding is cosmetic; vanilla can continue if a field is final.
            }
        }

        // A zero height prevents focus/navigation gaps when a version keeps a
        // stale reference in a secondary list.
        setIntField(widget, "field_22759", 0);
    }

    public static void drawButtonOverlay(Object widget, Object graphics, int mouseX, int mouseY) {
        String text = textOf(widget);
        if (!TITLE_BUTTONS.contains(widget) || text.isBlank() || isRealm(text) || graphics == null) {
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

        int lineY = y + Math.max(2, height - 4);
        boolean exit = isExit(text);
        boolean hovered = mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
        int accent = exit ? (hovered ? 0xffd6caff : 0xffaa9dff) : (hovered ? 0xff83ecff : 0xff7267ad);

        fill(graphics, x + 5, lineY, x + Math.max(6, width - 5), lineY + 2,
            exit ? 0x809b8cff : 0x506d638f);
        if (exit) {
            double time = System.nanoTime() / 240_000_000.0;
            double progress = (Math.sin(time) + 1.0) * 0.5;
            int knobX = x + 6 + (int) (progress * Math.max(1, width - 16));
            fill(graphics, knobX, lineY - 2, knobX + 5, lineY + 4, accent);
        } else if (hovered) {
            // A short moving glint makes the otherwise static vanilla button
            // feel like part of the Astra client without covering its label.
            double time = System.nanoTime() / 480_000_000.0;
            int glintX = x + 8 + (int) (((Math.sin(time) + 1.0) * 0.5) * Math.max(1, width - 24));
            fill(graphics, glintX, lineY - 1, glintX + 10, lineY + 1, 0x806dceff);
        }
    }

    private static void arrangeTitleScreen(Object screen) {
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
            String normalized = text.toLowerCase();
            if (isRealm(text)) {
                removeWidget(screen, children, widget);
            } else if (normalized.contains("singleplayer") || normalized.contains("single player")
                || normalized.contains("jeden gracz")) {
                singleplayer = widget;
            } else if (normalized.contains("multiplayer") || normalized.contains("wieloosob")) {
                multiplayer = widget;
            } else if (isOptions(text)) {
                options = widget;
            } else if (isExit(text)) {
                quit = widget;
            }
        }

        Integer screenWidth = firstIntField(screen, "field_22789", "width");
        Integer screenHeight = firstIntField(screen, "field_22790", "height");
        int width = screenWidth == null || screenWidth <= 0 ? 960 : screenWidth;
        int height = screenHeight == null || screenHeight <= 0 ? 540 : screenHeight;

        if (screenWidth == null || screenHeight == null || singleplayer == null
            || multiplayer == null || options == null || quit == null) {
            return;
        }

        // All values are scaled GUI units, from Screen, never framebuffer pixels.
        int buttonWidth = Math.min(200, Math.max(80, width - 32));
        int buttonHeight = 20;
        int x = (width - buttonWidth) / 2;
        int firstY = Math.max(76, Math.min(height / 4 + 48, height - 116));
        Object[] actions = {singleplayer, multiplayer, options, quit};
        for (int i = 0; i < actions.length; i++) {
            Object widget = actions[i];
            TITLE_BUTTONS.add(widget);
            int y = i == 3 ? Math.max(firstY + 76, height - 42) : firstY + i * 24;
            setPosition(widget, x, y);
            setWidth(widget, buttonWidth);
            setInt(widget, SET_HEIGHT_METHODS, buttonHeight);
        }

        for (Object widget : new ArrayList<>(children)) {
            if (widget == singleplayer || widget == multiplayer || widget == options || widget == quit) {
                continue;
            }
            Integer widgetWidth = invokeInt(widget, WIDTH_METHODS);
            if (isButtonLike(widget) && widgetWidth != null && widgetWidth <= 20) {
                removeWidget(screen, children, widget);
            }
        }
    }

    public static void beforeTitleRender(Object screen) {
        // SplashTextRenderer is a separate renderer, not part of the logo texture.
        Field splash = findField(screen.getClass(), "field_2586");
        if (splash != null && !splash.getType().isPrimitive()) {
            try {
                splash.setAccessible(true);
                splash.set(screen, null);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Optional on versions with a different title screen.
            }
        }
    }

    private static boolean isOptions(String text) {
        String normalized = text.toLowerCase();
        return normalized.contains("option") || normalized.contains("ustawien");
    }

    private static boolean isButtonLike(Object widget) {
        return widget != null && findMethod(widget.getClass(), "method_25369", 0) != null
            && invokeInt(widget, X_METHODS) != null && invokeInt(widget, Y_METHODS) != null;
    }

    private static List<Object> screenWidgets(Object screen) {
        Method childrenMethod = findMethod(screen.getClass(), "method_25396", 0);
        if (childrenMethod != null) {
            try {
                childrenMethod.setAccessible(true);
                Object value = childrenMethod.invoke(screen);
                if (value instanceof List<?> items) {
                    @SuppressWarnings("unchecked")
                    List<Object> cast = (List<Object>) items;
                    return cast;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Fall back to the field scan for older Screen implementations.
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
            removeFromList(list, widget);
        }
    }

    private static void removeFromList(List<Object> list, Object widget) {
        try {
            list.remove(widget);
        } catch (UnsupportedOperationException ignored) {
            // The visibility flags above still suppress rendering.
        }
    }

    private static void setPosition(Object widget, int x, int y) {
        setInt(widget, SET_X_METHODS, x);
        setInt(widget, SET_Y_METHODS, y);
    }

    private static void setWidth(Object widget, int width) {
        setInt(widget, SET_WIDTH_METHODS, width);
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

    private static void fill(Object graphics, int left, int top, int right, int bottom, int color) {
        for (Method method : allMethods(graphics.getClass())) {
            if (method.getParameterCount() != 5 || method.getReturnType() != void.class || !allInts(method.getParameterTypes())) {
                continue;
            }
            String name = method.getName();
            if (!name.equals("method_25294") && !name.equals("fill") && !name.equals("a")) {
                continue;
            }
            try {
                method.setAccessible(true);
                method.invoke(graphics, left, top, right, bottom, color);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Rendering the accent is optional; vanilla rendering remains intact.
            }
            return;
        }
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
                // Try the field-based compatibility path below.
            }
        }

        for (Field field : allFields(widget.getClass())) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            try {
                field.setAccessible(true);
                String value = readableString(field.get(widget));
                if (!value.isBlank()) {
                    return value;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Try the next field. Widgets differ between game versions.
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
        Method getString = findMethod(value.getClass(), "getString", 0);
        if (getString == null || getString.getReturnType() != String.class) {
            return "";
        }
        try {
            getString.setAccessible(true);
            return String.valueOf(getString.invoke(value));
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return "";
        }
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
                // Optional compatibility path.
            }
        }
        return result;
    }

    private static void setAlpha(Object value, float number) {
        float alpha = Math.min(1f, Math.max(0.84f, number));
        for (String methodName : ALPHA_METHODS) {
            Method method = findMethod(value.getClass(), methodName, 1);
            if (method == null || method.getParameterTypes()[0] != float.class) {
                continue;
            }
            try {
                method.setAccessible(true);
                method.invoke(value, alpha);
                return;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Try the field fallback.
            }
        }

        for (Field field : allFields(value.getClass())) {
            if (field.getType() != float.class || Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers())) {
                continue;
            }
            try {
                field.setAccessible(true);
                field.setFloat(value, alpha);
                return;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Alpha animation is cosmetic.
            }
        }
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
                // Try the next compatibility name.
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
                // Try the next compatibility name or the field fallback.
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
            // The visibility flags are enough when the field is unavailable.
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
                // Continue through the widget hierarchy.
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
            // Fall through to declared methods.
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
