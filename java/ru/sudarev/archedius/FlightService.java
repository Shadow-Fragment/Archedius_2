package ru.sudarev.archedius;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Полёт Архедиуса: взлёт на 10 блоков, затем планирование «виртуальными элитрами»
 * (нагрудник не трогаем). Планирование включает миксин LivingEntityMixin.
 */
public final class FlightService {
    private FlightService() {}

    private static final class Flight {
        double startY;
        int ticks;
        boolean gliding;
    }

    private static final Map<UUID, Flight> STATE = new HashMap<>();

    public static boolean isGliding(ServerPlayer p) {
        Flight f = STATE.get(p.getUUID());
        return f != null && f.gliding;
    }

    /** Вызывается миксином: считать ли существо способным планировать. */
    public static boolean virtualGlide(LivingEntity e) {
        if (e.level().isClientSide()) {
            return ClientBridge.glide && e.getId() == ClientBridge.selfId;
        }
        return e instanceof ServerPlayer sp && isGliding(sp);
    }

    public static void tryStart(ServerPlayer p) {
        ShardData d = ModData.get(p);
        if (!d.on("arch_flight")) return;
        if (STATE.containsKey(p.getUUID()) || !Cooldowns.ready(p, "flight")) return;
        if (p.isInWater() || p.isPassenger() || p.isFallFlying()) return;
        Flight f = new Flight();
        f.startY = p.getY();
        STATE.put(p.getUUID(), f);
    }

    private static void end(ServerPlayer p, Iterator<Map.Entry<UUID, Flight>> it) {
        it.remove();
        p.stopFallFlying();
        p.fallDistance = 0;
        Cooldowns.start(p, "flight", 40);
        ModNetworking.sync(p);
    }

    public static void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, Flight>> it = STATE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Flight> entry = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(entry.getKey());
            if (p == null || !p.isAlive()) {
                it.remove();
                continue;
            }
            Flight f = entry.getValue();
            ShardData d = ModData.get(p);
            if (!d.on("arch_flight")) {
                end(p, it);
                continue;
            }
            f.ticks++;
            if (!f.gliding) {
                if (p.getY() >= f.startY + 10.0 || f.ticks > 40) {
                    f.gliding = true;
                    ModNetworking.sync(p);
                    p.startFallFlying();
                } else {
                    Vec3 m = p.getDeltaMovement();
                    p.setDeltaMovement(m.x * 0.95, 0.65, m.z * 0.95);
                    p.hurtMarked = true;
                    p.fallDistance = 0;
                }
            } else {
                p.fallDistance = 0;
                if (f.ticks > 10 && (p.onGround() || p.isInWater())) {
                    end(p, it);
                }
            }
        }
    }

    public static void clear() {
        STATE.clear();
    }
}
