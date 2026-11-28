package ru.sudarev.archedius;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ModItems {
    private ModItems() {}

    public static final Map<Shard, Item> SHARDS = new EnumMap<>(Shard.class);
    /** Крупицы: пять осколков и Архедиус (кварц). */
    public static final Map<Shard, Item> FRAGMENTS = new EnumMap<>(Shard.class);
    public static Item ARCHEDIUS;
    public static Item DIVINE_UPGRADE;
    public static Block ALTAR;
    public static Item ALTAR_ITEM;
    public static CreativeModeTab TAB;

    public static void init() {
        for (Shard s : Shard.FIVE) {
            SHARDS.put(s, register(s.itemId, 1, Rarity.EPIC, props -> new ShardItem(props, s)));
        }
        ARCHEDIUS = register("archedius_essence", 1, Rarity.EPIC, ArchediusItem::new);

        for (Shard s : Shard.values()) {
            FRAGMENTS.put(s, register(s.fragmentId, 64, Rarity.RARE, Item::new));
        }
        DIVINE_UPGRADE = register("divine_upgrade", 64, Rarity.EPIC, Item::new);

        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, ArchediusMod.id("separation_altar"));
        ALTAR = Registry.register(BuiltInRegistries.BLOCK, blockKey,
                new SeparationAltarBlock(BlockBehaviour.Properties.of().setId(blockKey)
                        .strength(5.0F, 1200.0F).requiresCorrectToolForDrops()));
        ResourceKey<Item> altarItemKey = ResourceKey.create(Registries.ITEM, ArchediusMod.id("separation_altar"));
        ALTAR_ITEM = Registry.register(BuiltInRegistries.ITEM, altarItemKey,
                new BlockItem(ALTAR, new Item.Properties().setId(altarItemKey).useBlockDescriptionPrefix()));

        ResourceKey<CreativeModeTab> tabKey = ResourceKey.create(Registries.CREATIVE_MODE_TAB, ArchediusMod.id("main"));
        TAB = FabricCreativeModeTab.builder()
                .icon(() -> new ItemStack(ARCHEDIUS))
                .title(Component.translatable("itemGroup.archedius_shards"))
                .displayItems((params, output) -> {
                    for (Shard s : Shard.FIVE) output.accept(SHARDS.get(s));
                    output.accept(ARCHEDIUS);
                    for (Shard s : Shard.values()) output.accept(FRAGMENTS.get(s));
                    output.accept(DIVINE_UPGRADE);
                    output.accept(ALTAR_ITEM);
                })
                .build();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, tabKey, TAB);
    }

    private static Item register(String path, int stack, Rarity rarity, Function<Item.Properties, Item> factory) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ArchediusMod.id(path));
        Item item = factory.apply(new Item.Properties().setId(key).stacksTo(stack).rarity(rarity));
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }
}
