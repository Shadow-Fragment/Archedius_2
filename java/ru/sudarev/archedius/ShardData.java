package ru.sudarev.archedius;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Всё, что мод хранит об игроке.
 * powers: какие осколки впитаны (биты); off: выключенные способности; bought: купленные;
 * bloodCap: предел здоровья Крови; chosen: выбрал ли осколок; palette: цвета, на которых стоял Цвет;
 * counters: счётчики убийств и добычи для Знания; unlocked: открытые подсветки; tpRange: дальность телепорта.
 * Покупки, счётчики и палитра остаются у игрока, даже если осколок отнят.
 */
public record ShardData(int powers, List<String> off, List<String> bought, float bloodCap, boolean chosen,
                        int palette, Map<String, Integer> counters, List<String> unlocked, int tpRange) {

    public static final float FULL_HEALTH = 20.0F;
    public static final float MIN_CAP = 1.0F;
    public static final int MAX_RANGE = 16;

    public static final ShardData EMPTY =
            new ShardData(0, List.of(), List.of(), FULL_HEALTH, false, 0, Map.of(), List.of(), MAX_RANGE);

    public static final Codec<ShardData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("powers", 0).forGetter(ShardData::powers),
            Codec.STRING.listOf().optionalFieldOf("off", List.of()).forGetter(ShardData::off),
            Codec.STRING.listOf().optionalFieldOf("bought", List.of()).forGetter(ShardData::bought),
            Codec.FLOAT.optionalFieldOf("blood_cap", FULL_HEALTH).forGetter(ShardData::bloodCap),
            Codec.BOOL.optionalFieldOf("chosen", false).forGetter(ShardData::chosen),
            Codec.INT.optionalFieldOf("palette", 0).forGetter(ShardData::palette),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("counters", Map.of()).forGetter(ShardData::counters),
            Codec.STRING.listOf().optionalFieldOf("unlocked", List.of()).forGetter(ShardData::unlocked),
            Codec.INT.optionalFieldOf("tp_range", MAX_RANGE).forGetter(ShardData::tpRange)
    ).apply(i, ShardData::new));

    public static final StreamCodec<ByteBuf, ShardData> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    // ---------- запросы ----------

    public boolean has(Shard s) {
        return (powers & s.bit) != 0;
    }

    /** Осколок есть и общий переключатель осколка включён. */
    public boolean shardOn(Shard s) {
        return has(s) && !off.contains("shard:" + s.command);
    }

    /** Способность из каталога сейчас работает. */
    public boolean on(String id) {
        if (off.contains(id)) return false;
        Ab a = Ab.byId(id);
        if (a == null) return true;
        if (!shardOn(a.shard())) return false;
        return !a.paid() || bought.contains(id);
    }

    public boolean hasArchedius() {
        return has(Shard.ARCHEDIUS);
    }

    public boolean highlightOn(String key) {
        return shardOn(Shard.KNOWLEDGE) && unlocked.contains(key) && !off.contains("hl:" + key);
    }

    public int counter(String key) {
        return counters.getOrDefault(key, 0);
    }

    // ---------- изменения (возвращают новый объект) ----------

    private static final class Edit {
        int powers;
        List<String> off, bought, unlocked;
        float bloodCap;
        boolean chosen;
        int palette, tpRange;
        Map<String, Integer> counters;

        Edit(ShardData d) {
            powers = d.powers; off = d.off; bought = d.bought; unlocked = d.unlocked;
            bloodCap = d.bloodCap; chosen = d.chosen; palette = d.palette; tpRange = d.tpRange; counters = d.counters;
        }

        ShardData done() {
            return new ShardData(powers, off, bought, bloodCap, chosen, palette, counters, unlocked, tpRange);
        }
    }

    private static List<String> plus(List<String> list, String s) {
        if (list.contains(s)) return list;
        List<String> n = new ArrayList<>(list);
        n.add(s);
        return List.copyOf(n);
    }

    private static List<String> minus(List<String> list, String s) {
        List<String> n = new ArrayList<>(list);
        n.remove(s);
        return List.copyOf(n);
    }

    public ShardData withPower(Shard s) {
        Edit e = new Edit(this);
        e.powers |= s.bit;
        return e.done();
    }

    public ShardData withoutPower(Shard s) {
        Edit e = new Edit(this);
        e.powers &= ~s.bit;
        e.off = minus(e.off, "shard:" + s.command);
        return e.done();
    }

    public ShardData withArchedius() {
        Edit e = new Edit(this);
        e.powers |= Shard.ALL_FIVE_BITS | Shard.ARCHEDIUS.bit;
        return e.done();
    }

    /** Убирает все пять осколков и Архедиуса. */
    public ShardData withoutArchedius() {
        Edit e = new Edit(this);
        e.powers &= ~(Shard.ALL_FIVE_BITS | Shard.ARCHEDIUS.bit);
        List<String> n = new ArrayList<>(e.off);
        n.removeIf(s -> s.startsWith("shard:"));
        e.off = List.copyOf(n);
        return e.done();
    }

    public ShardData toggled(String id) {
        Edit e = new Edit(this);
        e.off = off.contains(id) ? minus(off, id) : plus(off, id);
        return e.done();
    }

    public ShardData withBought(String id) {
        Edit e = new Edit(this);
        e.bought = plus(bought, id);
        return e.done();
    }

    public ShardData withBloodCap(float cap) {
        Edit e = new Edit(this);
        e.bloodCap = cap;
        return e.done();
    }

    public ShardData withChosen(boolean value) {
        Edit e = new Edit(this);
        e.chosen = value;
        return e.done();
    }

    public ShardData withPalette(int mask) {
        Edit e = new Edit(this);
        e.palette = mask;
        return e.done();
    }

    public ShardData withCounter(String key, int value) {
        Edit e = new Edit(this);
        Map<String, Integer> m = new java.util.HashMap<>(counters);
        m.put(key, value);
        e.counters = Map.copyOf(m);
        return e.done();
    }

    public ShardData withUnlocked(String key) {
        Edit e = new Edit(this);
        e.unlocked = plus(unlocked, key);
        return e.done();
    }

    public ShardData withTpRange(int range) {
        Edit e = new Edit(this);
        e.tpRange = Math.max(2, Math.min(MAX_RANGE, range));
        return e.done();
    }

    /** После потери осколков в PvP: силы пропадают, покупки, счётчики и палитра остаются. */
    public ShardData clearedPowers() {
        Edit e = new Edit(this);
        e.powers = 0;
        e.off = List.of();
        e.bloodCap = FULL_HEALTH;
        e.chosen = true;
        return e.done();
    }
}
