package ru.sudarev.archedius;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Перезарядки способностей (в тиках сервера, живут до перезапуска сервера). */
public final class Cooldowns {
    private Cooldowns() {}

    private static final Map<String, Integer> READY_AT = new HashMap<>();

    public static int now(ServerPlayer p) {
        return ((ServerLevel) p.level()).getServer().getTickCount();
    }

    private static String key(ServerPlayer p, String ability) {
        return p.getUUID() + ":" + ability;
    }

    public static boolean ready(ServerPlayer p, String ability) {
        Integer t = READY_AT.get(key(p, ability));
        return t == null || now(p) >= t;
    }

    public static void start(ServerPlayer p, String ability, int ticks) {
        READY_AT.put(key(p, ability), now(p) + ticks);
    }

    public static void clear() {
        READY_AT.clear();
    }
}
