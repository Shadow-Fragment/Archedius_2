package ru.sudarev.archedius.client;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import ru.sudarev.archedius.ActionPayload;
import ru.sudarev.archedius.ArchediusMod;
import ru.sudarev.archedius.ClientBridge;
import ru.sudarev.archedius.SyncPayload;

public class ArchediusModClient implements ClientModInitializer {
    private static KeyMapping teleportKey;
    private static KeyMapping menuKey;

    private boolean jumpWasDown;
    private int lastPress = -100;
    private int tickCounter;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(ArchediusMod.id("main"));
        teleportKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.archedius_shards.teleport", InputConstants.KEY_V, category));
        menuKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.archedius_shards.menu", InputConstants.KEY_G, category));

        // Данные игрока от сервера
        ClientPlayNetworking.registerGlobalReceiver(SyncPayload.TYPE, (payload, context) -> {
            ClientBridge.data = payload.data();
            ClientBridge.glide = payload.glide();
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) ClientBridge.selfId = mc.player.getId();
            if (mc.screen instanceof AbilityScreen screen) screen.refresh();
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            tickCounter++;
            LocalPlayer player = client.player;
            if (player == null) return;

            ClientBridge.selfId = player.getId();
            ClientBridge.px = player.getX();
            ClientBridge.py = player.getY();
            ClientBridge.pz = player.getZ();

            while (teleportKey.consumeClick()) {
                ClientPlayNetworking.send(new ActionPayload("teleport", ""));
            }
            while (menuKey.consumeClick()) {
                if (client.screen == null) client.setScreen(new AbilityScreen());
            }

            // Двойное нажатие пробела в воздухе: полёт Архедиуса
            boolean down = client.options.keyJump.isDown();
            if (down && !jumpWasDown) {
                boolean airborne = !player.onGround() && !player.getAbilities().flying && !player.isFallFlying();
                if (tickCounter - lastPress <= 7 && airborne && client.screen == null) {
                    ClientPlayNetworking.send(new ActionPayload("flight", ""));
                    lastPress = -100;
                } else {
                    lastPress = tickCounter;
                }
            }
            jumpWasDown = down;
        });
    }
}
