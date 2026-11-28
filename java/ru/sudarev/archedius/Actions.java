package ru.sudarev.archedius;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Действия из меню (клавиша G) и клавиш. Сервер проверяет всё сам. */
public final class Actions {
    private Actions() {}

    public static void handle(ServerPlayer p, String action, String arg) {
        switch (action) {
            case "teleport" -> Abilities.teleport(p);
            case "flight" -> FlightService.tryStart(p);
            case "toggle" -> toggle(p, arg);
            case "buy" -> buy(p, arg);
            case "extract" -> extract(p, arg);
            case "fragment" -> fragment(p, arg);
            case "separate" -> separate(p);
            case "range" -> range(p, arg);
            default -> { }
        }
    }

    private static void say(ServerPlayer p, String text) {
        p.sendSystemMessage(Component.literal(text));
    }

    private static void toggle(ServerPlayer p, String id) {
        ShardData d = ModData.get(p);
        boolean valid = false;
        if (id.startsWith("shard:")) {
            Shard s = Shard.byName(id.substring(6));
            valid = s != null && d.has(s);
        } else if (id.startsWith("hl:")) {
            valid = d.has(Shard.KNOWLEDGE) && d.unlocked().contains(id.substring(3));
        } else {
            Ab a = Ab.byId(id);
            valid = a != null && d.has(a.shard());
        }
        if (valid) ModData.set(p, d.toggled(id));
    }

    private static void buy(ServerPlayer p, String id) {
        ShardData d = ModData.get(p);
        Ab a = Ab.byId(id);
        if (a == null || !a.paid() || !d.has(a.shard())) return;
        if (d.bought().contains(id)) return;
        Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(a.priceItem()));
        if (PowerManager.count(p, item) < a.priceCount()) {
            say(p, "Не хватает ресурсов: нужно " + a.priceText() + ".");
            return;
        }
        if (p.experienceLevel < a.priceLevels()) {
            say(p, "Не хватает опыта: нужно " + a.priceLevels() + " уровней.");
            return;
        }
        PowerManager.remove(p, item, a.priceCount());
        p.giveExperienceLevels(-a.priceLevels());
        ModData.set(p, d.withBought(id));
        p.sendSystemMessage(Component.literal("Способность куплена: " + a.title() + ".").withStyle(ChatFormatting.GREEN));
    }

    public static void extract(ServerPlayer p, String name) {
        ShardData d = ModData.get(p);
        Shard s = Shard.byName(name);
        if (s == null || !d.has(s)) {
            say(p, "У вас нет такого осколка.");
            return;
        }
        if (s == Shard.ARCHEDIUS) {
            ModData.set(p, d.withoutArchedius());
            PowerManager.giveOrDrop(p, Stamp.newShard(Shard.ARCHEDIUS));
            say(p, "Вы извлекли Сущность Архедиуса.");
            return;
        }
        if (d.hasArchedius()) {
            say(p, "Пока вы Архедиус, достаньте Сущность Архедиуса целиком или разделитесь (кнопка в меню или алтарь).");
            return;
        }
        ShardData nd = d.withoutPower(s);
        if (s == Shard.BLOOD) nd = nd.withBloodCap(ShardData.FULL_HEALTH);
        ModData.set(p, nd);
        PowerManager.giveOrDrop(p, Stamp.newShard(s));
        say(p, "Вы извлекли осколок: " + s.title + ".");
    }

    private static void fragment(ServerPlayer p, String name) {
        ShardData d = ModData.get(p);
        Shard s = Shard.byName(name);
        if (s == null || !d.has(s)) return;
        Item res = s.resourceItem();
        if (PowerManager.count(p, res) < Shard.FRAGMENT_COST) {
            say(p, "Нужно " + Shard.FRAGMENT_COST + " " + s.resourceName + ".");
            return;
        }
        PowerManager.remove(p, res, Shard.FRAGMENT_COST);
        PowerManager.giveOrDrop(p, new ItemStack(ModItems.FRAGMENTS.get(s)));
        say(p, "Вы получили крупицу: " + s.title + ".");
    }

    private static void separate(ServerPlayer p) {
        ShardData d = ModData.get(p);
        if (!d.hasArchedius()) return;
        ModData.set(p, d.withoutArchedius());
        ShardRegistry.freeArchediusFlagOnly(((net.minecraft.server.level.ServerLevel) p.level()).getServer());
        PowerManager.giveAllFiveShards(p);
        say(p, "Вы разделились на пять осколков.");
    }

    private static void range(ServerPlayer p, String arg) {
        try {
            int r = Integer.parseInt(arg);
            ModData.set(p, ModData.get(p).withTpRange(r));
        } catch (NumberFormatException ignored) {
            // игнорируем неверное значение
        }
    }
}
