package ru.sudarev.archedius;

import java.util.Set;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Активные способности. */
public final class Abilities {
    private Abilities() {}

    /** Цена одного телепорта в единицах голода (6 = три «окорока»). */
    public static final int TP_HUNGER_COST = 6;

    public static final int COLOR_LIGHT = 0xFFD21F;
    public static final int COLOR_SHADOW = 0x151515;
    public static final int COLOR_ARCHEDIUS = 0xFFFFFF;

    public static boolean holdsGrimoire(ServerPlayer p) {
        ItemStack a = p.getMainHandItem();
        ItemStack b = p.getOffhandItem();
        return Stamp.weapon(a, "ar_book") || Stamp.weapon(b, "ar_book");
    }

    private static boolean fits(ServerLevel level, ServerPlayer p, Vec3 feet) {
        return level.noCollision(p, p.getBoundingBox().move(feet.subtract(p.position())));
    }

    /** Цвет частиц с учётом приоритета: Архедиус, затем Свет днём или Тень ночью. */
    private static int particleColor(ShardData d, boolean day) {
        if (d.shardOn(Shard.ARCHEDIUS)) return COLOR_ARCHEDIUS;
        boolean light = d.on("light_teleport");
        boolean shadow = d.on("shadow_teleport");
        if (light && shadow) return day ? COLOR_LIGHT : COLOR_SHADOW;
        return light ? COLOR_LIGHT : COLOR_SHADOW;
    }

    public static ParticleOptions dust(int rgb, float size) {
        return new DustParticleOptions(rgb, size);
    }

    public static void teleport(ServerPlayer p) {
        ShardData d = ModData.get(p);
        if (!d.on("light_teleport") && !d.on("shadow_teleport")) {
            bar(p, "Телепорт: купите способность в меню (клавиша G).", ChatFormatting.GRAY);
            return;
        }
        if (!Cooldowns.ready(p, "teleport")) return;

        FoodData food = p.getFoodData();
        if (food.getFoodLevel() < TP_HUNGER_COST) {
            bar(p, "Слишком голодны для телепорта.", ChatFormatting.RED);
            return;
        }

        ServerLevel level = (ServerLevel) p.level();
        double range = d.tpRange();
        if (holdsGrimoire(p)) range = Math.min(24.0, range * 1.5);

        Vec3 from = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        Vec3 to = from.add(look.scale(range));
        BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 origin = p.position();
        Vec3 dest = null;
        double max = range;

        if (hit.getType() != HitResult.Type.MISS) {
            // Телепорт туда, куда смотрите: на точку попадания взгляда
            Vec3 loc = hit.getLocation();
            Direction face = hit.getDirection();
            double baseY;
            if (face == Direction.UP) baseY = loc.y + 0.01;
            else if (face == Direction.DOWN) baseY = loc.y - 1.85;
            else baseY = loc.y - 1.0;
            double bx = loc.x + face.getStepX() * 0.35;
            double bz = loc.z + face.getStepZ() * 0.35;
            for (double dy : new double[]{0.0, -0.5, 0.5, -1.0, 1.0}) {
                Vec3 cand = new Vec3(bx, baseY + dy, bz);
                if (fits(level, p, cand)) {
                    dest = cand;
                    break;
                }
            }
            max = from.distanceTo(loc);
        }
        if (dest == null) {
            // Запасной вариант: шагаем назад по лучу, пока есть место
            for (double t = max; t >= 1.0; t -= 0.25) {
                Vec3 cand = origin.add(look.scale(t));
                if (fits(level, p, cand)) {
                    dest = cand;
                    break;
                }
            }
        }
        if (dest == null || dest.distanceTo(origin) < 0.5) {
            bar(p, "Впереди нет места для телепорта.", ChatFormatting.GRAY);
            return;
        }

        boolean day = PowerTicker.isDay(level);
        ParticleOptions fx = dust(particleColor(d, day), 1.5F);
        level.sendParticles(fx, origin.x, origin.y + 1.0, origin.z, 25, 0.3, 0.5, 0.3, 0.02);

        p.teleportTo(level, dest.x, dest.y, dest.z, Set.<Relative>of(), p.getYRot(), p.getXRot(), true);
        p.fallDistance = 0;

        food.setFoodLevel(food.getFoodLevel() - TP_HUNGER_COST);
        Cooldowns.start(p, "teleport", 10);

        level.sendParticles(fx, dest.x, dest.y + 1.0, dest.z, 25, 0.3, 0.5, 0.3, 0.02);
        level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    public static void bar(ServerPlayer p, String text, ChatFormatting color) {
        p.displayClientMessage(Component.literal(text).withStyle(color), true);
    }
}
