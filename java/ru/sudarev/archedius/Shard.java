package ru.sudarev.archedius;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

/** Пять осколков и сам Архедиус. */
public enum Shard {
    LIGHT("light", "light_shard", "light_fragment", "Свет", 1, "minecraft:gold_ingot", "золота"),
    COLOR("color", "color_shard", "color_fragment", "Цвет", 2, "minecraft:lapis_lazuli", "лазурита"),
    KNOWLEDGE("knowledge", "knowledge_shard", "knowledge_fragment", "Знание", 4, "minecraft:emerald", "изумрудов"),
    BLOOD("blood", "blood_shard", "blood_fragment", "Кровь", 8, "minecraft:redstone", "красной пыли"),
    SHADOW("shadow", "shadow_shard", "shadow_fragment", "Тень", 16, "minecraft:amethyst_shard", "аметистов"),
    ARCHEDIUS("archedius", "archedius_essence", "archedius_fragment", "Архедиус", 32, "minecraft:quartz", "кварца");

    public static final Shard[] FIVE = {LIGHT, COLOR, KNOWLEDGE, BLOOD, SHADOW};
    public static final int ALL_FIVE_BITS = 31;
    /** Сколько ресурса нужно на одну крупицу. */
    public static final int FRAGMENT_COST = 8;

    public final String command;
    public final String itemId;
    public final String fragmentId;
    public final String title;
    public final int bit;
    public final String resourceId;
    public final String resourceName;

    Shard(String command, String itemId, String fragmentId, String title, int bit, String resourceId, String resourceName) {
        this.command = command;
        this.itemId = itemId;
        this.fragmentId = fragmentId;
        this.title = title;
        this.bit = bit;
        this.resourceId = resourceId;
        this.resourceName = resourceName;
    }

    public Item resourceItem() {
        return BuiltInRegistries.ITEM.getValue(Identifier.parse(resourceId));
    }

    public static Shard byName(String name) {
        for (Shard s : values()) {
            if (s.command.equalsIgnoreCase(name)) return s;
        }
        return null;
    }
}
