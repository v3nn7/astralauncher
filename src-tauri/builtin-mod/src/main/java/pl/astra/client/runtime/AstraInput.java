package pl.astra.client.runtime;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * Reads movement/mouse key states for the keystrokes widget and counts CPS.
 *
 * KeyBindings are found by scanning GameOptions for fields of type class_304
 * and identifying them by translation key (method_1431, e.g. "key.forward"),
 * so no per-version field names are needed. isPressed is method_1434.
 * Both verified against intermediary 1.21.1 and 1.21.11.
 */
public final class AstraInput {
    public static final String FORWARD = "key.forward";
    public static final String LEFT = "key.left";
    public static final String BACK = "key.back";
    public static final String RIGHT = "key.right";
    public static final String JUMP = "key.jump";
    public static final String ATTACK = "key.attack";
    public static final String USE = "key.use";

    private static final Map<String, Object> BINDINGS = new HashMap<>();
    private static Object bindingsFor;
    private static Method isPressed;
    private static Method translationKey;
    private static final Deque<Long> LEFT_CLICKS = new ArrayDeque<>();
    private static final Deque<Long> RIGHT_CLICKS = new ArrayDeque<>();
    private static boolean wasAttack;
    private static boolean wasUse;

    private AstraInput() { }

    /** Call once per rendered frame; samples attack/use edges for CPS. */
    public static void sample() {
        long now = System.nanoTime();
        boolean attack = pressed(ATTACK);
        boolean use = pressed(USE);
        if (attack && !wasAttack) LEFT_CLICKS.addLast(now);
        if (use && !wasUse) RIGHT_CLICKS.addLast(now);
        wasAttack = attack;
        wasUse = use;
        trim(LEFT_CLICKS, now);
        trim(RIGHT_CLICKS, now);
    }

    public static int leftCps() { return LEFT_CLICKS.size(); }

    public static int rightCps() { return RIGHT_CLICKS.size(); }

    private static void trim(Deque<Long> clicks, long now) {
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1_000_000_000L) clicks.removeFirst();
    }

    public static boolean pressed(String key) {
        Object binding = binding(key);
        if (binding == null || isPressed == null) return false;
        try {
            return Boolean.TRUE.equals(isPressed.invoke(binding));
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }

    private static Object binding(String key) {
        Object options = AstraClient.gameOptions();
        if (options == null) return null;
        if (options != bindingsFor) {
            bindingsFor = options;
            BINDINGS.clear();
            scan(options);
        }
        return BINDINGS.get(key);
    }

    private static void scan(Object options) {
        Class<?> bindingClass = AstraClient.classOrNull("net.minecraft.class_304");
        if (bindingClass == null) return;
        isPressed = AstraClient.findMethod(bindingClass, "method_1434", 0);
        translationKey = AstraClient.findMethod(bindingClass, "method_1431", 0);
        if (isPressed == null || translationKey == null) return;
        try {
            isPressed.setAccessible(true);
            translationKey.setAccessible(true);
        } catch (RuntimeException ignored) {
        }
        for (Field field : AstraClient.allFields(options.getClass())) {
            if (Modifier.isStatic(field.getModifiers()) || !bindingClass.isAssignableFrom(field.getType())) continue;
            try {
                field.setAccessible(true);
                Object binding = field.get(options);
                if (binding == null) continue;
                Object id = translationKey.invoke(binding);
                if (id instanceof String name) BINDINGS.putIfAbsent(name, binding);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
    }
}
