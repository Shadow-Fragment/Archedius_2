package ru.sudarev.archedius;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Метка «этот осколок учтён в реестре» и распознавание наших предметов. */
public final class Stamp {
    private Stamp() {}

    public static boolean marked(ItemStack st) {
        CustomData cd = st.get(DataComponents.CUSTOM_DATA);
        return cd != null && cd.contains("ar_claimed");
    }

    public static void mark(ItemStack st) {
        st.set(DataComponents.CUSTOM_DATA, CustomData.EMPTY.update(tag -> tag.putBoolean("ar_claimed", true)));
    }

    /** Какой осколок (или Сущность) этот предмет, либо null. */
    public static Shard shardOf(ItemStack st) {
        if (st.isEmpty()) return null;
        for (Shard s : Shard.FIVE) {
            if (st.is(ModItems.SHARDS.get(s))) return s;
        }
        if (st.is(ModItems.ARCHEDIUS)) return Shard.ARCHEDIUS;
        return null;
    }

    /** Новый, уже учтённый предмет осколка. */
    public static ItemStack newShard(Shard s) {
        Item item = s == Shard.ARCHEDIUS ? ModItems.ARCHEDIUS : ModItems.SHARDS.get(s);
        ItemStack st = new ItemStack(item);
        mark(st);
        return st;
    }

    /** Предметы мода, которые не горят и не взрываются. */
    public static boolean divine(ItemStack st) {
        if (st.isEmpty()) return false;
        if (shardOf(st) != null) return true;
        if (st.is(ModItems.DIVINE_UPGRADE)) return true;
        for (Item f : ModItems.FRAGMENTS.values()) {
            if (st.is(f)) return true;
        }
        return false;
    }

    /** Есть ли у предмета метка оружия осколка (ключи ar_shadow, ar_color и т. д.). */
    public static boolean weapon(ItemStack st, String key) {
        if (st.isEmpty()) return false;
        CustomData cd = st.get(DataComponents.CUSTOM_DATA);
        return cd != null && cd.contains(key);
    }
}
