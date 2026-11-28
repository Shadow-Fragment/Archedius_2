package ru.sudarev.archedius;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Выдача достижений (через команду от имени сервера, чтобы не зависеть от внутреннего устройства). */
public final class Adv {
    private Adv() {}

    private static final Set<String> SENT = new HashSet<>();

    public static void grant(ServerPlayer p, String id) {
        if (!SENT.add(p.getUUID() + ":" + id)) return;
        MinecraftServer server = ((ServerLevel) p.level()).getServer();
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(),
                "advancement grant " + p.getScoreboardName() + " only " + ArchediusMod.MOD_ID + ":" + id);
    }

    /** Достижение за получение силы осколка. */
    public static void onGain(ServerPlayer p, Shard s) {
        switch (s) {
            case SHADOW -> grant(p, "shadow_assassin");
            case LIGHT -> grant(p, "divine_light");
            case COLOR -> grant(p, "paint_world");
            case KNOWLEDGE -> grant(p, "great_sage");
            case BLOOD -> grant(p, "drop_of_blood");
            case ARCHEDIUS -> grant(p, "great_hope");
        }
    }

    public static void forgetSession() {
        SENT.clear();
    }
}
