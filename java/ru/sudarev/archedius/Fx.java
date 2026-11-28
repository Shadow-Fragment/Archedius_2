package ru.sudarev.archedius;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/** Эффекты зелий. Ищем по id, чтобы не зависеть от переименований констант. */
public final class Fx {
    private Fx() {}

    public static Holder<MobEffect> of(String name) {
        return BuiltInRegistries.MOB_EFFECT.get(Identifier.withDefaultNamespace(name)).orElseThrow();
    }

    public static final Holder<MobEffect> REGENERATION = of("regeneration");
    public static final Holder<MobEffect> SPEED = of("speed");
    public static final Holder<MobEffect> STRENGTH = of("strength");
    public static final Holder<MobEffect> RESISTANCE = of("resistance");
    public static final Holder<MobEffect> NIGHT_VISION = of("night_vision");
    public static final Holder<MobEffect> BLINDNESS = of("blindness");
    public static final Holder<MobEffect> WEAKNESS = of("weakness");
    public static final Holder<MobEffect> WITHER = of("wither");
    public static final Holder<MobEffect> SLOW_FALLING = of("slow_falling");
    public static final Holder<MobEffect> ABSORPTION = of("absorption");
    public static final Holder<MobEffect> FIRE_RESISTANCE = of("fire_resistance");

    /** Пассивный бонус: без частиц, значок виден. */
    public static void passive(LivingEntity e, Holder<MobEffect> effect, int ticks, int amplifier) {
        e.addEffect(new MobEffectInstance(effect, ticks, amplifier, true, false, true));
    }

    /** Обычный эффект (дебаффы на противнике). */
    public static void normal(LivingEntity e, Holder<MobEffect> effect, int ticks, int amplifier) {
        e.addEffect(new MobEffectInstance(effect, ticks, amplifier, false, true, true));
    }
}
