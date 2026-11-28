package ru.sudarev.archedius;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Подсветка существ осколком Знания (контур сквозь стены). Вызывается миксином на клиенте. */
public final class HighlightClient {
    private HighlightClient() {}

    private static final double RADIUS = 64.0;

    public static boolean shouldGlow(Entity e) {
        ShardData d = ClientBridge.data;
        if (d.unlocked().isEmpty() || !d.has(Shard.KNOWLEDGE)) return false;
        if (e.getId() == ClientBridge.selfId || !(e instanceof LivingEntity)) return false;
        String key = e instanceof Player ? "mob:player" : "mob:" + BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        if (!d.highlightOn(key)) return false;
        return e.distanceToSqr(ClientBridge.px, ClientBridge.py, ClientBridge.pz) <= RADIUS * RADIUS;
    }
}
