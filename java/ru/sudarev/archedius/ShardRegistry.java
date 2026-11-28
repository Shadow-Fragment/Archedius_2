package ru.sudarev.archedius;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.server.MinecraftServer;

/**
 * Уникальность осколков. Осколок занят, пока существует: впитан игроком или лежит предметом
 * где угодно (в сундуке, шалкере, эндер-сундуке, инвентаре). Если предмет уничтожен
 * (упал в бездну), осколок освобождается и его можно создать снова.
 */
public final class ShardRegistry {
    private ShardRegistry() {}

    private static Claims get(MinecraftServer server) {
        return server.overworld().getAttachedOrCreate(ModData.CLAIMS);
    }

    private static void set(MinecraftServer server, Claims c) {
        server.overworld().setAttached(ModData.CLAIMS, c);
    }

    public static boolean isTaken(MinecraftServer server, Shard s) {
        return get(server).taken().contains(s.command);
    }

    /** Занимает осколок. Возвращает false, если он уже занят. Архедиус занимает и все пять осколков. */
    public static boolean claim(MinecraftServer server, Shard s) {
        List<String> list = new ArrayList<>(get(server).taken());
        if (list.contains(s.command)) return false;
        list.add(s.command);
        if (s == Shard.ARCHEDIUS) {
            for (Shard five : Shard.FIVE) {
                if (!list.contains(five.command)) list.add(five.command);
            }
        }
        set(server, new Claims(List.copyOf(list)));
        return true;
    }

    /** Освобождает осколок. Для Архедиуса освобождает и все пять (Сущность уничтожена). */
    public static void free(MinecraftServer server, Shard s) {
        List<String> list = new ArrayList<>(get(server).taken());
        list.remove(s.command);
        if (s == Shard.ARCHEDIUS) {
            for (Shard five : Shard.FIVE) list.remove(five.command);
        }
        set(server, new Claims(List.copyOf(list)));
    }

    /** Освобождает только флаг Архедиуса (разделение на пять осколков-предметов). */
    public static void freeArchediusFlagOnly(MinecraftServer server) {
        List<String> list = new ArrayList<>(get(server).taken());
        list.remove(Shard.ARCHEDIUS.command);
        set(server, new Claims(List.copyOf(list)));
    }

    public static List<Shard> freeShards(MinecraftServer server) {
        List<Shard> out = new ArrayList<>();
        for (Shard s : Shard.FIVE) {
            if (!isTaken(server, s)) out.add(s);
        }
        return out;
    }
}
