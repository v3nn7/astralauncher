package pl.astra.client.runtime;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Prymitywy rysowania dla HUD i menu.
 *
 * Wszystko idzie przez refleksję ze skanowaniem po sygnaturze (nie po nazwie),
 * więc działa na 1.20.x / 1.21.x / 26.x mimo różnych nazw metod. Metody są
 * cache'owane per klasa, więc w trakcie klatki nie ma kosztownego szukania.
 */
public final class AstraDraw {
    private static final Map<Class<?>, Method> FILL_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> TEXT_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Boolean> TEXT_USES_STRING = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Boolean> TEXT_SHADOW_FLAG = new ConcurrentHashMap<>();
    private static Method textWidthMethod;
    private static Method styledTextWidthMethod;
    private static boolean styledTextWidthResolved;
    private static Object textRenderer;
    private static boolean textRendererResolved;
    private static final Map<Class<?>, Method> SCISSOR_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> DISABLE_SCISSOR_CACHE = new ConcurrentHashMap<>();

    private AstraDraw() {
    }

    // -------------------------------------------------------------------- fill

    public static void fill(Object drawContext, int left, int top, int right, int bottom, int color) {
        if (drawContext == null || left >= right || top >= bottom || (color >>> 24) == 0) {
            return;
        }
        Method method = resolveFill(drawContext.getClass());
        if (method == null) {
            return;
        }
        try {
            method.setAccessible(true);
            method.invoke(drawContext, left, top, right, bottom, color);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            FILL_CACHE.remove(drawContext.getClass());
        }
    }

    private static Method resolveFill(Class<?> type) {
        Method cached = FILL_CACHE.get(type);
        if (cached != null) {
            return cached;
        }
        Method found = null;
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 5) {
                    continue;
                }
                if (method.getReturnType() != void.class) {
                    continue;
                }
                boolean ints = true;
                for (Class<?> param : method.getParameterTypes()) {
                    if (param != int.class) {
                        ints = false;
                        break;
                    }
                }
                if (!ints) {
                    continue;
                }
                String name = method.getName();
                if (name.equals("method_25294") || name.equals("fill") || name.equals("a") || name.equals("method_51748")) {
                    found = method;
                    break;
                }
                if (found == null) {
                    found = method;
                }
            }
            if (found != null && (found.getName().equals("method_25294") || found.getName().equals("fill"))) {
                break;
            }
        }
        if (found != null) {
            FILL_CACHE.put(type, found);
        }
        return found;
    }

    // ------------------------------------------------------------------- panel

    /** Prosty, „miękki” panel: tło + obramowanie + lekkie ścięcie rogów. */
    public static void panel(Object drawContext, int x, int y, int width, int height, int background, int border) {
        panel(drawContext, x, y, width, height, background, border, 4);
    }

    public static void panel(Object drawContext, int x, int y, int width, int height, int background, int border, int radius) {
        if (width <= 0 || height <= 0) {
            return;
        }
        int r = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        boolean hasBorder = (border >>> 24) != 0;
        boolean hasBg = (background >>> 24) != 0;
        if (hasBg) {
            int inset = hasBorder ? 1 : 0;
            shape(drawContext, x + inset, y + inset, width - inset * 2, height - inset * 2, Math.max(0, r - inset), background);
        }
        if (hasBorder) {
            shapeBorder(drawContext, x, y, width, height, r, border);
        }
    }

    /** Crisp 1px perimeter border with rounded corners (never bleeds behind translucent fill). */
    private static void shapeBorder(Object drawContext, int x, int y, int width, int height, int radius, int color) {
        if (radius <= 1) {
            outline(drawContext, x, y, width, height, color);
            return;
        }
        // Left & right vertical edges
        fill(drawContext, x, y + radius, x + 1, y + height - radius, color);
        fill(drawContext, x + width - 1, y + radius, x + width, y + height - radius, color);
        // Top & bottom curved rows
        for (int i = 0; i < radius; i++) {
            int inset = insetFor(radius, i);
            if (i == 0) {
                fill(drawContext, x + inset, y, x + width - inset, y + 1, color);
                fill(drawContext, x + inset, y + height - 1, x + width - inset, y + height, color);
            } else {
                int prevInset = insetFor(radius, i - 1);
                int seg = Math.max(1, prevInset - inset);
                fill(drawContext, x + inset, y + i, x + inset + seg, y + i + 1, color);
                fill(drawContext, x + width - inset - seg, y + i, x + width - inset, y + i + 1, color);
                fill(drawContext, x + inset, y + height - 1 - i, x + inset + seg, y + height - i, color);
                fill(drawContext, x + width - inset - seg, y + height - 1 - i, x + width - inset, y + height - i, color);
            }
        }
    }

    /** Prostokąt ze ścięciami: środek jednym `fill`, rogi pasami 1px. */
    private static void shape(Object drawContext, int x, int y, int width, int height, int radius, int color) {
        if (width <= 0 || height <= 0) {
            return;
        }
        if (radius <= 1) {
            fill(drawContext, x, y, x + width, y + height, color);
            return;
        }
        fill(drawContext, x, y + radius, x + width, y + height - radius, color);
        for (int i = 0; i < radius; i++) {
            int inset = insetFor(radius, i);
            fill(drawContext, x + inset, y + i, x + width - inset, y + i + 1, color);
            fill(drawContext, x + inset, y + height - 1 - i, x + width - inset, y + height - i, color);
        }
    }

    private static int insetFor(int radius, int row) {
        double dy = radius - row - 0.5;
        double inside = Math.sqrt(Math.max(0.0, radius * (double) radius - dy * dy));
        return (int) Math.round(radius - inside);
    }

    public static void outline(Object drawContext, int x, int y, int width, int height, int color) {
        fill(drawContext, x, y, x + width, y + 1, color);
        fill(drawContext, x, y + height - 1, x + width, y + height, color);
        fill(drawContext, x, y + 1, x + 1, y + height - 1, color);
        fill(drawContext, x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    /** Clips drawing to a GUI-space rectangle; returns false when unavailable. */
    public static boolean scissor(Object drawContext, int left, int top, int right, int bottom) {
        if (drawContext == null || right <= left || bottom <= top) return false;
        Method method = SCISSOR_CACHE.get(drawContext.getClass());
        if (method == null) {
            method = findFourIntMethod(drawContext.getClass(),
                new String[] {"method_44379", "enableScissor"});
            if (method != null) SCISSOR_CACHE.put(drawContext.getClass(), method);
        }
        if (method == null) return false;
        try {
            method.setAccessible(true);
            method.invoke(drawContext, left, top, right, bottom);
            return true;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            SCISSOR_CACHE.remove(drawContext.getClass());
            return false;
        }
    }

    public static void disableScissor(Object drawContext) {
        if (drawContext == null) return;
        Method method = DISABLE_SCISSOR_CACHE.get(drawContext.getClass());
        if (method == null) {
            method = AstraClient.findMethod(drawContext.getClass(), "method_44385", 0);
            if (method == null) method = AstraClient.findMethod(drawContext.getClass(), "disableScissor", 0);
            if (method != null) DISABLE_SCISSOR_CACHE.put(drawContext.getClass(), method);
        }
        if (method != null) {
            try { method.setAccessible(true); method.invoke(drawContext); }
            catch (ReflectiveOperationException | RuntimeException ignored) { DISABLE_SCISSOR_CACHE.remove(drawContext.getClass()); }
        }
    }

    private static Method findFourIntMethod(Class<?> type, String[] names) {
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (Modifier.isStatic(method.getModifiers()) || method.getReturnType() != void.class || method.getParameterCount() != 4) continue;
                boolean matches = true;
                for (Class<?> parameter : method.getParameterTypes()) matches &= parameter == int.class;
                if (!matches) continue;
                for (String name : names) if (name.equals(method.getName())) return method;
            }
        }
        return null;
    }

    /** Applies a scale around the given top-left point. Caller must balance with popScale. */
    public static boolean pushScale(Object drawContext, int anchorX, int anchorY, float scale) {
        if (drawContext == null || Math.abs(scale - 1f) < 0.001f) return false;
        Object matrices = null;
        for (String name : new String[] {"method_51448", "getMatrices"}) {
            matrices = AstraClient.invoke(drawContext, name);
            if (matrices != null) break;
        }
        if (matrices == null) return false;
        Method push = AstraClient.findMethod(matrices.getClass(), "method_22903", 0);
        if (push == null) push = AstraClient.findMethod(matrices.getClass(), "push", 0);
        Method pop = AstraClient.findMethod(matrices.getClass(), "method_22909", 0);
        if (pop == null) pop = AstraClient.findMethod(matrices.getClass(), "pop", 0);
        Method scaleMethod = null;
        for (Method candidate : matrices.getClass().getMethods()) {
            if ((!candidate.getName().equals("method_22905") && !candidate.getName().equals("scale")) || candidate.getParameterCount() != 3) continue;
            Class<?>[] p = candidate.getParameterTypes();
            if ((p[0] == float.class || p[0] == double.class) && p[0] == p[1] && p[1] == p[2]) { scaleMethod = candidate; break; }
        }
        Method translate = null;
        for (Method candidate : matrices.getClass().getMethods()) {
            if ((!candidate.getName().equals("method_22904") && !candidate.getName().equals("translate")) || candidate.getParameterCount() != 3) continue;
            Class<?>[] p = candidate.getParameterTypes();
            if ((p[0] == float.class || p[0] == double.class) && p[0] == p[1] && p[1] == p[2]) { translate = candidate; break; }
        }
        if (push == null || pop == null || scaleMethod == null || translate == null) return false;
        boolean pushed = false;
        try {
            push.setAccessible(true); translate.setAccessible(true); scaleMethod.setAccessible(true);
            push.invoke(matrices);
            pushed = true;
            Class<?> numberType = translate.getParameterTypes()[0];
            Object tx = numberType == float.class ? (Object) ((float) anchorX * (1f - scale)) : (Object) ((double) anchorX * (1d - scale));
            Object ty = numberType == float.class ? (Object) ((float) anchorY * (1f - scale)) : (Object) ((double) anchorY * (1d - scale));
            Object tz = Float.valueOf(0f);
            if (numberType == double.class) tz = Double.valueOf(0d);
            translate.invoke(matrices, tx, ty, tz);
            Object factor = numberType == float.class ? (Object) scale : (Object) (double) scale;
            scaleMethod.invoke(matrices, factor, factor, factor);
            return true;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            if (pushed) {
                try { pop.setAccessible(true); pop.invoke(matrices); }
                catch (ReflectiveOperationException | RuntimeException ignoredAgain) { }
            }
            return false;
        }
    }

    public static void popScale(Object drawContext) {
        if (drawContext == null) return;
        Object matrices = AstraClient.invoke(drawContext, "method_51448");
        if (matrices == null) matrices = AstraClient.invoke(drawContext, "getMatrices");
        if (matrices == null) return;
        Method pop = AstraClient.findMethod(matrices.getClass(), "method_22909", 0);
        if (pop == null) pop = AstraClient.findMethod(matrices.getClass(), "pop", 0);
        try { if (pop != null) { pop.setAccessible(true); pop.invoke(matrices); } }
        catch (ReflectiveOperationException | RuntimeException ignored) { }
    }

    /** Pionowy gradient: maksymalnie ~24 pasy, żeby nie zabijać klatki. */
    public static void gradient(Object drawContext, int x, int y, int width, int height, int from, int to) {
        if (height <= 0 || width <= 0) {
            return;
        }
        int maxBands = 24;
        int bandHeight = Math.max(1, (int) Math.ceil(height / (double) maxBands));
        for (int offset = 0; offset < height; offset += bandHeight) {
            float t = height == 1 ? 0f : offset / (float) (height - 1);
            int bottom = Math.min(height, offset + bandHeight);
            fill(drawContext, x, y + offset, x + width, y + bottom, mix(from, to, t));
        }
    }

    public static int mix(int from, int to, float t) {
        float clamped = Math.max(0f, Math.min(1f, t));
        int a = Math.round(((from >>> 24) & 0xff) + (((to >>> 24) & 0xff) - ((from >>> 24) & 0xff)) * clamped);
        int r = Math.round(((from >> 16) & 0xff) + (((to >> 16) & 0xff) - ((from >> 16) & 0xff)) * clamped);
        int g = Math.round(((from >> 8) & 0xff) + (((to >> 8) & 0xff) - ((from >> 8) & 0xff)) * clamped);
        int b = Math.round((from & 0xff) + ((to & 0xff) - (from & 0xff)) * clamped);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static int withAlpha(int color, float alpha) {
        int a = Math.round(Math.max(0f, Math.min(1f, alpha)) * 255f);
        return (a << 24) | (color & 0x00ffffff);
    }

    // ----------------------------------------------------------- wymiary ekranu

    /**
     * Szerokość widoku: gettery DrawContext zweryfikowane na 1.21.11
     * (method_51421 = getScaledWindowWidth), potem pola Screen.
     */
    public static Integer screenWidth(Object target) {
        return viewport(target, new String[] {"method_51421", "getScaledWindowWidth"}, new String[] {"field_22789", "width"});
    }

    /** Wysokość widoku: method_51443 = getScaledWindowHeight (1.21.11). */
    public static Integer screenHeight(Object target) {
        return viewport(target, new String[] {"method_51443", "getScaledWindowHeight"}, new String[] {"field_22790", "height"});
    }

    private static Integer viewport(Object target, String[] methodNames, String[] fieldNames) {
        if (target == null) {
            return null;
        }
        for (String name : methodNames) {
            Method method = AstraClient.findMethod(target.getClass(), name, 0);
            if (method == null || method.getReturnType() != int.class) {
                continue;
            }
            try {
                method.setAccessible(true);
                Object value = method.invoke(target);
                if (value instanceof Integer number && number > 0) {
                    return number;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        for (String name : fieldNames) {
            Field field = AstraClient.findField(target.getClass(), name);
            if (field == null || field.getType() != int.class) {
                continue;
            }
            try {
                field.setAccessible(true);
                int value = field.getInt(target);
                if (value > 0) {
                    return value;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return null;
    }

    // -------------------------------------------------------------------- tekst

    public static Object textRenderer() {
        if (!textRendererResolved) {
            textRendererResolved = true;
            Object minecraft = AstraClient.minecraft();
            if (minecraft != null) {
                Class<?> rendererClass = AstraClient.classOrNull("net.minecraft.class_327");
                Field exact = AstraClient.findField(minecraft.getClass(), "field_1772");
                if (exact != null) {
                    textRenderer = read(exact, minecraft);
                } else if (rendererClass != null) {
                    for (Field field : AstraClient.allFields(minecraft.getClass())) {
                        if (Modifier.isStatic(field.getModifiers())) {
                            continue;
                        }
                        if (field.getType() == rendererClass) {
                            textRenderer = read(field, minecraft);
                            break;
                        }
                    }
                }
            }
        }
        return textRenderer;
    }

    public static void text(Object drawContext, String value, int x, int y, int color) {
        text(drawContext, value, x, y, color, true);
    }

    public static void text(Object drawContext, String value, int x, int y, int color, boolean shadow) {
        text(drawContext, value, x, y, color, shadow, AstraTheme.FONT_REGULAR);
    }

    public static void textMedium(Object drawContext, String value, int x, int y, int color, boolean shadow) {
        text(drawContext, value, x, y, color, shadow, AstraTheme.FONT_MEDIUM);
    }

    public static void text(Object drawContext, String value, int x, int y, int color,
                            boolean shadow, String fontId) {
        if (drawContext == null || value == null || value.isEmpty()) {
            return;
        }
        Object renderer = textRenderer();
        if (renderer == null) {
            return;
        }
        Method method = resolveText(drawContext.getClass(), renderer);
        if (method == null) {
            return;
        }
        boolean usesString = Boolean.TRUE.equals(TEXT_USES_STRING.get(drawContext.getClass()));
        boolean hasShadow = Boolean.TRUE.equals(TEXT_SHADOW_FLAG.get(drawContext.getClass()));
        Object textArgument = usesString ? value : AstraClient.text(value, fontId);
        if (textArgument == null) {
            return;
        }
        Class<?>[] params = method.getParameterTypes();
        Object[] arguments = new Object[params.length];
        arguments[0] = renderer;
        arguments[1] = textArgument;
        arguments[2] = x;
        arguments[3] = y;
        arguments[4] = color;
        for (int i = 5; i < params.length; i++) {
            if (params[i] == boolean.class) {
                arguments[i] = shadow && hasShadow && i == 5 ? Boolean.TRUE : Boolean.FALSE;
            } else if (params[i] == int.class) {
                arguments[i] = 0;
            } else if (params[i] == float.class) {
                arguments[i] = 0f;
            } else {
                return;
            }
        }
        try {
            method.setAccessible(true);
            method.invoke(drawContext, arguments);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            TEXT_CACHE.remove(drawContext.getClass());
        }
    }

    public static void textShadowed(Object drawContext, String value, int x, int y, int color) {
        text(drawContext, value, x + 1, y + 1, AstraDraw.withAlpha(0x000000, 0.45f), false);
        text(drawContext, value, x, y, color, false);
    }

    public static void textCentered(Object drawContext, String value, int centerX, int y, int color) {
        textShadowed(drawContext, value, centerX - textWidth(value) / 2, y, color);
    }

    public static int textWidth(String value) {
        return textWidth(value, AstraTheme.FONT_REGULAR);
    }

    public static int textWidth(String value, String fontId) {
        if (value == null || value.isEmpty()) {
            return 0;
        }
        Object renderer = textRenderer();
        if (renderer == null) {
            return value.length() * 6;
        }
        Class<?> textClass = AstraClient.classOrNull("net.minecraft.class_2561");
        Class<?> visitableClass = AstraClient.classOrNull("net.minecraft.class_5348");
        if (!styledTextWidthResolved && textClass != null) {
            styledTextWidthMethod = findStyledWidthMethod(renderer.getClass(), textClass, visitableClass);
            styledTextWidthResolved = styledTextWidthMethod != null;
        }
        if (styledTextWidthMethod != null) {
            try {
                Object styledText = AstraClient.text(value, fontId);
                if (styledText == null) throw new IllegalStateException("Minecraft did not create a styled text value");
                Object result = styledTextWidthMethod.invoke(renderer, styledText);
                if (result instanceof Integer width) return width;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                styledTextWidthMethod = null;
                styledTextWidthResolved = false;
            }
        }
        if (textWidthMethod == null) {
            Method exact = AstraClient.findMethod(renderer.getClass(), "method_1727", 1);
            if (exact != null && exact.getParameterTypes()[0] == String.class && exact.getReturnType() == int.class) {
                textWidthMethod = exact;
            } else {
                for (Method method : renderer.getClass().getMethods()) {
                    if (Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 1) {
                        continue;
                    }
                    if (method.getParameterTypes()[0] == String.class && method.getReturnType() == int.class) {
                        textWidthMethod = method;
                        break;
                    }
                }
            }
            if (textWidthMethod != null) {
                try {
                    textWidthMethod.setAccessible(true);
                } catch (RuntimeException ignored) {
                }
            }
        }
        if (textWidthMethod == null) {
            return value.length() * 6;
        }
        try {
            Object result = textWidthMethod.invoke(renderer, value);
            if (result instanceof Integer width) {
                return width;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        return value.length() * 6;
    }

    private static Method findStyledWidthMethod(Class<?> rendererClass, Class<?> textClass, Class<?> visitableClass) {
        Method fallback = null;
        for (Method method : rendererClass.getMethods()) {
            if (Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 1
                || method.getReturnType() != int.class) continue;
            Class<?> parameter = method.getParameterTypes()[0];
            boolean acceptsText = parameter == textClass || (visitableClass != null && parameter == visitableClass);
            if (!acceptsText) continue;
            String name = method.getName();
            if (name.equals("method_27525") || name.equals("getWidth")) return method;
            if (fallback == null) fallback = method;
        }
        return fallback;
    }

    /** Truncates using the same styled font that the renderer uses. */
    public static String fitText(String value, int maximumWidth, String fontId) {
        if (value == null || value.isEmpty() || maximumWidth <= 0) return "";
        if (textWidth(value, fontId) <= maximumWidth) return value;
        String ellipsis = "…";
        int end = value.length();
        while (end > 0 && textWidth(value.substring(0, end) + ellipsis, fontId) > maximumWidth) {
            end -= Character.charCount(value.codePointBefore(end));
        }
        return end <= 0 ? "" : value.substring(0, end).stripTrailing() + ellipsis;
    }

    private static Method resolveText(Class<?> type, Object renderer) {
        Method cached = TEXT_CACHE.get(type);
        if (cached != null) {
            return cached;
        }
        Class<?> textClass = AstraClient.classOrNull("net.minecraft.class_2561");
        Method best = null;
        boolean bestString = false;
        List<Method> candidates = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                candidates.add(method);
            }
        }
        for (Method method : candidates) {
            if (Modifier.isStatic(method.getModifiers())) {
                continue;
            }
            Class<?>[] params = method.getParameterTypes();
            if (params.length < 5) {
                continue;
            }
            if (!params[0].isAssignableFrom(renderer.getClass()) && !renderer.getClass().isAssignableFrom(params[0])) {
                continue;
            }
            boolean stringArgument = params[1] == String.class;
            boolean textArgument = textClass != null && params[1] == textClass;
            if (!stringArgument && !textArgument) {
                continue;
            }
            if (params[2] != int.class || params[3] != int.class || params[4] != int.class) {
                continue;
            }
            boolean restOk = true;
            for (int i = 5; i < params.length; i++) {
                Class<?> param = params[i];
                if (param != boolean.class && param != int.class && param != float.class) {
                    restOk = false;
                    break;
                }
            }
            if (!restOk) {
                continue;
            }
            // Styled Text pozwala użyć fontu Astra; wybieramy go przed String.
            if (best == null || (!stringArgument && bestString)
                || (stringArgument == bestString && params.length < best.getParameterCount())) {
                best = method;
                bestString = stringArgument;
            }
        }
        if (best != null) {
            TEXT_CACHE.put(type, best);
            TEXT_USES_STRING.put(type, bestString);
            TEXT_SHADOW_FLAG.put(type, best.getParameterCount() > 5 && best.getParameterTypes()[5] == boolean.class);
        }
        return best;
    }

    private static Object read(Field field, Object target) {
        try {
            field.setAccessible(true);
            return field.get(target);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }
}
