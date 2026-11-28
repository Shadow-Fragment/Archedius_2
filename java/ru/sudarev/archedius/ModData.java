package ru.sudarev.archedius;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;

public final class ModData {
    private ModData() {}

    /** Данные игрока (сохраняются в мире и переживают смерть). */
    public static final AttachmentType<ShardData> SHARDS = AttachmentRegistry.create(
            ArchediusMod.id("shards"),
            builder -> builder
                    .initializer(() -> ShardData.EMPTY)
                    .persistent(ShardData.CODEC)
                    .copyOnDeath());

    /** Занятые осколки (хранится на верхнем мире). */
    public static final AttachmentType<Claims> CLAIMS = AttachmentRegistry.create(
            ArchediusMod.id("claims"),
            builder -> builder
                    .initializer(() -> Claims.EMPTY)
                    .persistent(Claims.CODEC));

    public static void init() {
        // Вызов нужен, чтобы класс загрузился и регистрация произошла.
    }

    public static ShardData get(ServerPlayer p) {
        return p.getAttachedOrCreate(SHARDS);
    }

    /** Сохраняет данные и сразу отправляет их игроку для меню. */
    public static void set(ServerPlayer p, ShardData d) {
        p.setAttached(SHARDS, d);
        ModNetworking.sync(p);
    }
}
