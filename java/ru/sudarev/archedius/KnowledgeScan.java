package ru.sudarev.archedius;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;

/** Осколок Знания: счётчики открывают подсветку; руды показываются подсказкой в панели действий. */
public final class KnowledgeScan {
    private KnowledgeScan() {}

    public static final int UNLOCK_AT = 10;

    private static final Map<Block, String> ORE_CACHE = new HashMap<>();

    private static final Map<String, String> ORE_TITLES = new LinkedHashMap<>();

    static {
        ORE_TITLES.put("diamond", "Алмазы");
        ORE_TITLES.put("emerald", "Изумруды");
        ORE_TITLES.put("iron", "Железо");
        ORE_TITLES.put("gold", "Золото");
        ORE_TITLES.put("coal", "Уголь");
        ORE_TITLES.put("copper", "Медь");
        ORE_TITLES.put("redstone", "Редстоун");
        ORE_TITLES.put("lapis", "Лазурит");
        ORE_TITLES.put("quartz", "Кварц");
        ORE_TITLES.put("ancient_debris", "Древние обломки");
    }

    private static String classify(String path) {
        if (path.contains("diamond_ore")) return "diamond";
        if (path.contains("emerald_ore")) return "emerald";
        if (path.contains("iron_ore")) return "iron";
        if (path.contains("gold_ore")) return "gold";
        if (path.contains("coal_ore")) return "coal";
        if (path.contains("copper_ore")) return "copper";
        if (path.contains("redstone_ore")) return "redstone";
        if (path.contains("lapis_ore")) return "lapis";
        if (path.contains("quartz_ore")) return "quartz";
        if (path.equals("ancient_debris")) return "ancient_debris";
        return "";
    }

    /** Ключ руды ("diamond") или null. */
    public static String oreKey(Block b) {
        String v = ORE_CACHE.computeIfAbsent(b, k -> classify(BuiltInRegistries.BLOCK.getKey(k).getPath()));
        return v.isEmpty() ? null : v;
    }

    /** Читаемое название ключа подсветки ("ore:diamond", "mob:minecraft:zombie", "mob:player"). */
    public static Component title(String key) {
        if (key.startsWith("ore:")) {
            return Component.literal("Руда: " + ORE_TITLES.getOrDefault(key.substring(4), key.substring(4)));
        }
        if (key.equals("mob:player")) return Component.literal("Игроки");
        try {
            EntityType<?> t = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(key.substring(4)));
            return t.getDescription();
        } catch (Throwable e) {
            return Component.literal(key);
        }
    }

    /** Увеличивает счётчик и открывает подсветку по достижении порога. */
    public static void count(ServerPlayer p, String key) {
        ShardData d = ModData.get(p);
        if (!d.shardOn(Shard.KNOWLEDGE)) return;
        int n = d.counter(key) + 1;
        d = d.withCounter(key, n);
        if (n >= UNLOCK_AT && !d.unlocked().contains(key)) {
            d = d.withUnlocked(key);
            p.sendSystemMessage(Component.literal("Знание открыло подсветку: ").withStyle(ChatFormatting.GREEN)
                    .append(title(key)).append(Component.literal(" (включается в меню, клавиша G)")));
            Adv.grant(p, "great_knowledge");
        }
        ModData.set(p, d);
    }

    private static String direction(double dx, double dz) {
        String[] names = {"В", "ЮВ", "Ю", "ЮЗ", "З", "СЗ", "С", "СВ"};
        int i = (int) Math.round(Math.toDegrees(Math.atan2(dz, dx)) / 45.0);
        return names[((i % 8) + 8) % 8];
    }

    /** Ищет ближайшие руды открытых типов и пишет подсказку в панель действий. */
    public static void scan(ServerPlayer p, ShardData d, ServerLevel level) {
        Map<String, double[]> best = new LinkedHashMap<>();
        for (String key : d.unlocked()) {
            if (key.startsWith("ore:") && d.highlightOn(key)) best.put(key.substring(4), null);
        }
        if (best.isEmpty()) return;

        int r = Abilities.holdsGrimoire(p) ? 24 : 16;
        BlockPos c = p.blockPosition();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    m.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                    if (!level.isInWorldBounds(m) || !level.hasChunkAt(m)) continue;
                    String key = oreKey(level.getBlockState(m).getBlock());
                    if (key == null || !best.containsKey(key)) continue;
                    double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    double[] cur = best.get(key);
                    if (cur == null || dist < cur[0]) best.put(key, new double[]{dist, dx, dy, dz});
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, double[]> e : best.entrySet()) {
            double[] v = e.getValue();
            if (v == null) continue;
            if (sb.length() > 0) sb.append("  |  ");
            sb.append(ORE_TITLES.getOrDefault(e.getKey(), e.getKey())).append(' ')
                    .append((int) Math.round(v[0])).append(" м ").append(direction(v[1], v[3]));
            if (v[2] > 2) sb.append(" ↑");
            else if (v[2] < -2) sb.append(" ↓");
        }
        if (sb.length() > 0) Abilities.bar(p, sb.toString(), ChatFormatting.AQUA);
    }
}
