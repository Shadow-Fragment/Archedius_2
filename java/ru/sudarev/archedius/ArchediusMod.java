package ru.sudarev.archedius;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;

public class ArchediusMod implements ModInitializer {
    public static final String MOD_ID = "archedius_shards";

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModData.init();
        ModItems.init();
        ModNetworking.init();
        ModEvents.init();
        ModCommands.init();
    }
}
