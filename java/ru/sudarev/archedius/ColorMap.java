package ru.sudarev.archedius;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Осколок Цвета. Любой блок получает ближайший из 16 цветов (по цвету на карте).
 * Окрашенные блоки (шерсть, бетон, бетонный порошок, терракота, ковры, стекло) дают
 * полный эффект, остальные (песок, трава, камень...) дают более мягкий.
 */
public final class ColorMap {
    private ColorMap() {}

    public static final List<String> COLORS = List.of("white", "orange", "magenta", "light_blue", "yellow", "lime",
            "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");

    private static final int[] RGB = {0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F,
            0xF38BAA, 0x474F52, 0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21};

    private static final String[] SUFFIXES = {"_wool", "_concrete_powder", "_concrete", "_terracotta", "_carpet", "_stained_glass"};

    /** Полные эффекты для окрашенных блоков (в порядке COLORS). */
    private static final String[] FULL = {"slow_falling", "fire_resistance", "luck", "dolphins_grace", "strength", "haste",
            "absorption", "haste", "speed", "water_breathing", "jump_boost", "speed", "health_boost", "resistance",
            "regeneration", "jump_boost"};

    /** Мягкие эффекты для остальных блоков (сильные заменены более слабыми). */
    private static final String[] MILD = {"slow_falling", "fire_resistance", "luck", "dolphins_grace", "haste", "haste",
            "luck", "haste", "speed", "water_breathing", "jump_boost", "speed", "luck", "luck",
            "regeneration", "jump_boost"};

    private static final Map<Block, Integer> CACHE = new HashMap<>();
    private static final Holder<MobEffect>[] FULL_FX = build(FULL);
    private static final Holder<MobEffect>[] MILD_FX = build(MILD);

    @SuppressWarnings("unchecked")
    private static Holder<MobEffect>[] build(String[] ids) {
        Holder<MobEffect>[] out = (Holder<MobEffect>[]) new Holder[ids.length];
        for (int i = 0; i < ids.length; i++) out[i] = Fx.of(ids[i]);
        return out;
    }

    /** Индекс цвета для окрашенного блока, иначе -1. */
    private static int exactIndex(Block block) {
        String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
        for (String suffix : SUFFIXES) {
            if (path.endsWith(suffix)) {
                return COLORS.indexOf(path.substring(0, path.length() - suffix.length()));
            }
        }
        return -1;
    }

    private static int nearest(int rgb) {
        int best = 0;
        long bestDist = Long.MAX_VALUE;
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        for (int i = 0; i < RGB.length; i++) {
            int dr = r - ((RGB[i] >> 16) & 255), dg = g - ((RGB[i] >> 8) & 255), db = b - (RGB[i] & 255);
            long dist = (long) dr * dr + (long) dg * dg + (long) db * db;
            if (dist < bestDist) {
                bestDist = dist;
                best = i;
            }
        }
        return best;
    }

    /** Индекс цвета блока под ногами или -1. Второе значение: полный ли эффект. */
    public static int colorIndex(BlockState state, ServerLevel level, BlockPos pos) {
        Block block = state.getBlock();
        Integer cached = CACHE.get(block);
        if (cached != null) return cached;
        int idx = exactIndex(block);
        if (idx < 0) {
            int col = state.getMapColor(level, pos).col;
            idx = col == 0 ? -1 : nearest(col) + 100; // +100: мягкий эффект
        }
        CACHE.put(block, idx);
        return idx;
    }

    public static int baseIndex(int idx) {
        return idx >= 100 ? idx - 100 : idx;
    }

    public static Holder<MobEffect> effectFor(int idx) {
        if (idx < 0) return null;
        return idx >= 100 ? MILD_FX[idx - 100] : FULL_FX[idx];
    }
}
