package ru.sudarev.archedius;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

public final class ModNetworking {
    private ModNetworking() {}

    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(ActionPayload.TYPE, ActionPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SyncPayload.TYPE, SyncPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ActionPayload.TYPE,
                (payload, context) -> Actions.handle(context.player(), payload.action(), payload.arg()));
    }

    public static void sync(ServerPlayer p) {
        try {
            ServerPlayNetworking.send(p, new SyncPayload(ModData.get(p), FlightService.isGliding(p)));
        } catch (Throwable ignored) {
            // игрок ещё не подключился полностью
        }
    }
}
