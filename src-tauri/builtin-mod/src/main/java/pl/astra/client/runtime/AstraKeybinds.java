package pl.astra.client.runtime;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.WeakHashMap;

/** Rejestruje skrót menu w zwykłej liście Sterowania Minecrafta. */
public final class AstraKeybinds {
    private static final String KEY_ID = "key.astra.open_menu";
    private static final Map<Object, Object> BINDINGS = new WeakHashMap<>();

    private AstraKeybinds() {
    }

    public static synchronized void register(Object options) {
        if (options == null || BINDINGS.containsKey(options)) return;
        try {
            Class<?> keyClass = Class.forName("net.minecraft.class_304");
            Field keysField = findField(options.getClass(), "field_1839", "allKeys");
            if (keysField == null || !keysField.getType().isArray()) return;
            keysField.setAccessible(true);

            Object binding = findExisting((Object[]) keysField.get(options), keyClass);
            if (binding == null) {
                binding = createBinding(keyClass);
                if (binding == null) return;
                Object[] current = (Object[]) keysField.get(options);
                Object[] expanded = (Object[]) Array.newInstance(keyClass, current.length + 1);
                System.arraycopy(current, 0, expanded, 0, current.length);
                expanded[current.length] = binding;
                keysField.set(options, expanded);

                // Klawiatury zostały wcześniej wczytane przez GameOptions.
                // Wczytujemy je ponownie już z klawiszem Astra na liście.
                Method load = findMethod(options.getClass(), "method_1636", "load");
                if (load != null) {
                    load.setAccessible(true);
                    load.invoke(options);
                }
            }
            BINDINGS.put(options, binding);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    public static boolean matches(Object options, Object keyInput, int keyCode, int scanCode) {
        register(options);
        Object binding;
        synchronized (AstraKeybinds.class) {
            binding = BINDINGS.get(options);
        }
        if (binding == null) return keyCode == 344;

        for (Method method : binding.getClass().getMethods()) {
            if (!method.getName().equals("method_1417") && !method.getName().equals("matchesKey")) continue;
            Class<?>[] parameters = method.getParameterTypes();
            try {
                method.setAccessible(true);
                if (parameters.length == 1 && keyInput != null && parameters[0].isInstance(keyInput)) {
                    return Boolean.TRUE.equals(method.invoke(binding, keyInput));
                }
                if (parameters.length == 2 && parameters[0] == int.class && parameters[1] == int.class) {
                    return Boolean.TRUE.equals(method.invoke(binding, keyCode, scanCode));
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return false;
    }

    public static String boundKeyLabel(Object options) {
        register(options);
        Object binding;
        synchronized (AstraKeybinds.class) {
            binding = BINDINGS.get(options);
        }
        if (binding != null) {
            Object text = AstraClient.invoke(binding, "method_16007");
            if (text == null) text = AstraClient.invoke(binding, "getBoundKeyLocalizedText");
            if (text != null) {
                Object label = AstraClient.invoke(text, "method_10851");
                if (label == null) label = AstraClient.invoke(text, "getString");
                if (label instanceof String value && !value.isBlank()) return value;
            }
        }
        return "Right Shift";
    }

    /** Changes the menu binding in Minecraft's Controls list and refreshes lookup state. */
    public static boolean setBoundKey(Object options, int keyCode, int scanCode) {
        register(options);
        Object binding;
        synchronized (AstraKeybinds.class) { binding = BINDINGS.get(options); }
        if (binding == null) return false;
        Object key = makeInputKey(keyCode, scanCode);
        if (key == null) return false;
        for (Method method : binding.getClass().getMethods()) {
            if (!method.getName().equals("method_1422") && !method.getName().equals("setBoundKey")) continue;
            if (method.getParameterCount() != 1 || !method.getParameterTypes()[0].isInstance(key)) continue;
            try {
                method.setAccessible(true);
                method.invoke(binding, key);
                Class<?> bindingClass = binding.getClass();
                for (Method updater : bindingClass.getMethods()) {
                    if ((updater.getName().equals("method_1426") || updater.getName().equals("updateKeysByCode"))
                        && Modifier.isStatic(updater.getModifiers()) && updater.getParameterCount() == 0) {
                        updater.setAccessible(true);
                        updater.invoke(null);
                        break;
                    }
                }
                Method save = AstraClient.findMethod(options.getClass(), "method_1640", 0);
                if (save == null) save = AstraClient.findMethod(options.getClass(), "write", 0);
                if (save != null) {
                    try { save.setAccessible(true); save.invoke(options); }
                    catch (ReflectiveOperationException | RuntimeException ignored) { }
                }
                return true;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return false;
    }

    private static Object makeInputKey(int keyCode, int scanCode) {
        Class<?> inputUtil = AstraClient.classOrNull("net.minecraft.class_3675");
        if (inputUtil == null) return null;
        Object modernInput = null;
        Class<?> keyInputClass = AstraClient.classOrNull("net.minecraft.class_11908");
        if (keyInputClass != null) {
            for (Constructor<?> constructor : keyInputClass.getDeclaredConstructors()) {
                Class<?>[] types = constructor.getParameterTypes();
                if ((types.length == 2 || types.length == 3) && types[0] == int.class && types[1] == int.class
                    && (types.length == 2 || types[2] == int.class)) {
                    try {
                        constructor.setAccessible(true);
                        modernInput = types.length == 2
                            ? constructor.newInstance(keyCode, scanCode)
                            : constructor.newInstance(keyCode, scanCode, 0);
                    }
                    catch (ReflectiveOperationException | RuntimeException ignored) { }
                    if (modernInput != null) break;
                }
            }
        }
        for (Method method : inputUtil.getMethods()) {
            if ((!method.getName().equals("method_15985") && !method.getName().equals("fromKeyCode"))
                || !Modifier.isStatic(method.getModifiers())) continue;
            Class<?>[] types = method.getParameterTypes();
            Object[] arguments = null;
            if (types.length == 2 && types[0] == int.class && types[1] == int.class) {
                arguments = new Object[] {keyCode, scanCode};
            } else if (types.length == 1 && types[0] == int.class) {
                arguments = new Object[] {keyCode};
            } else if (types.length == 1 && modernInput != null && types[0].isInstance(modernInput)) {
                arguments = new Object[] {modernInput};
            }
            if (arguments == null) continue;
            try { method.setAccessible(true); Object result = method.invoke(null, arguments); if (result != null) return result; }
            catch (ReflectiveOperationException | RuntimeException ignored) { }
        }
        return null;
    }

    private static Object findExisting(Object[] keys, Class<?> keyClass) {
        if (keys == null) return null;
        for (Object key : keys) {
            if (key == null || !keyClass.isInstance(key)) continue;
            for (String methodName : new String[] {"method_1431", "getId", "method_1412", "getTranslationKey"}) {
                try {
                    Method method = keyClass.getMethod(methodName);
                    Object value = method.invoke(key);
                    if (KEY_ID.equals(value)) return key;
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
        }
        return null;
    }

    private static Object createBinding(Class<?> keyClass) {
        for (Constructor<?> constructor : keyClass.getDeclaredConstructors()) {
            Class<?>[] types = constructor.getParameterTypes();
            Object[] args = arguments(types);
            if (args == null) continue;
            try {
                constructor.setAccessible(true);
                return constructor.newInstance(args);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return null;
    }

    private static Object[] arguments(Class<?>[] types) {
        if (types.length == 3 && types[0] == String.class && types[1] == int.class) {
            Object category = category(types[2]);
            return category == null ? null : new Object[] {KEY_ID, 344, category};
        }
        if (types.length == 4 && types[0] == String.class && types[2] == int.class) {
            Object inputType = inputType(types[1]);
            Object category = category(types[3]);
            return inputType == null || category == null ? null
                : new Object[] {KEY_ID, inputType, 344, category};
        }
        if (types.length == 5 && types[0] == String.class && types[2] == int.class && types[4] == int.class) {
            Object inputType = inputType(types[1]);
            Object category = category(types[3]);
            return inputType == null || category == null ? null
                : new Object[] {KEY_ID, inputType, 344, category, 0};
        }
        return null;
    }

    private static Object category(Class<?> type) {
        if (type == String.class) return "key.categories.misc";
        return staticField(type, "field_62556", "MISC");
    }

    private static Object inputType(Class<?> type) {
        return staticField(type, "field_36753", "KEYSYM");
    }

    private static Object staticField(Class<?> type, String... names) {
        for (String name : names) {
            Field field = findField(type, name);
            if (field == null || !Modifier.isStatic(field.getModifiers())) continue;
            try {
                field.setAccessible(true);
                return field.get(null);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return null;
    }

    private static Field findField(Class<?> type, String... names) {
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            for (String name : names) {
                try {
                    return current.getDeclaredField(name);
                } catch (NoSuchFieldException ignored) {
                }
            }
        }
        return null;
    }

    private static Method findMethod(Class<?> type, String... names) {
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            for (String name : names) {
                try {
                    return current.getDeclaredMethod(name);
                } catch (NoSuchMethodException ignored) {
                }
            }
        }
        return null;
    }
}
