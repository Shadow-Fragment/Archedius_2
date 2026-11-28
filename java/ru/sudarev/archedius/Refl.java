package ru.sudarev.archedius;

import java.lang.reflect.Method;

/** Безопасный вызов методов по имени (если класс в игре называется иначе, мод не падает). */
public final class Refl {
    private Refl() {}

    public static Object call(Object target, String method) {
        try {
            Method m = target.getClass().getMethod(method);
            m.setAccessible(true);
            return m.invoke(target);
        } catch (Throwable t) {
            return null;
        }
    }
}
