package ru.sudarev.archedius;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** Выдача и отъём сил, выдача предметов. */
public final class PowerManager {
    private PowerManager() {}

    public static boolean grant(ServerPlayer p, Shard s) {
        ShardData d = ModData.get(p);
        if (d.has(s)) return false;
        ModData.set(p, d.withPower(s));
        if (s == Shard.KNOWLEDGE) grantRecipes(p);
        Adv.onGain(p, s);
        return true;
    }

    public static void grantArchedius(ServerPlayer p) {
        ModData.set(p, ModData.get(p).withArchedius());
        grantRecipes(p);
        for (Shard s : Shard.values()) Adv.onGain(p, s);
    }

    /** Знание: открываем все рецепты командой, чтобы не зависеть от внутреннего API рецептов. */
    public static void grantRecipes(ServerPlayer p) {
        MinecraftServer server = ((ServerLevel) p.level()).getServer();
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(),
                "recipe give " + p.getScoreboardName() + " *");
    }

    public static void giveAllFiveShards(ServerPlayer p) {
        for (Shard s : Shard.FIVE) giveOrDrop(p, Stamp.newShard(s));
    }

    public static void giveOrDrop(ServerPlayer p, ItemStack stack) {
        if (!p.getInventory().add(stack)) {
            dropAt(p, stack);
        }
    }

    public static void dropAt(ServerPlayer p, ItemStack stack) {
        ServerLevel level = (ServerLevel) p.level();
        ItemEntity entity = new ItemEntity(level, p.getX(), p.getY() + 0.5, p.getZ(), stack);
        entity.setDefaultPickUpDelay();
        level.addFreshEntity(entity);
    }

    public static int count(ServerPlayer p, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }

    public static void remove(ServerPlayer p, net.minecraft.world.item.Item item, int amount) {
        int left = amount;
        for (int i = 0; i < p.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(item)) {
                int take = Math.min(left, s.getCount());
                s.shrink(take);
                left -= take;
            }
        }
    }
}
