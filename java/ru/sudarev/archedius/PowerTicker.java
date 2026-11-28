package ru.sudarev.archedius;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Пассивные способности: вызывается каждый тик сервера для каждого игрока. */
public final class PowerTicker {
    private PowerTicker() {}

    private static final Identifier BLOOD_MODIFIER = ArchediusMod.id("blood_cap");

    public static boolean isDay(ServerLevel level) {
        return level.dimension() == Level.OVERWORLD && level.isBrightOutside();
    }

    public static void tick(ServerPlayer p, int tick) {
        if (!p.isAlive() || p.isSpectator()) return;
        ShardData d = ModData.get(p);
        applyBloodCap(p, d);
        if (d.powers() == 0) return;
        ServerLevel level = (ServerLevel) p.level();

        // Кровь: выпитое зелье исцеления возвращает потерянный максимум здоровья
        if (d.on("blood_potions") && d.bloodCap() < ShardData.FULL_HEALTH
                && p.isUsingItem() && p.getUseItemRemainingTicks() == 1) {
            ItemStack used = p.getUseItem();
            if (used.is(Items.POTION)) {
                PotionContents pc = used.get(DataComponents.POTION_CONTENTS);
                if (pc != null) {
                    if (pc.is(Potions.HEALING)) restoreCap(p, 2.0F);
                    else if (pc.is(Potions.STRONG_HEALING)) restoreCap(p, 3.0F);
                }
            }
        }

        // Архедиус: плавное падение после пролёта 5 блоков
        if (d.on("arch_fall") && !p.onGround() && p.fallDistance > 5 && !FlightService.isGliding(p)) {
            Fx.passive(p, Fx.SLOW_FALLING, 100, 0);
        }

        if (tick % 20 == 0) scanItems(p);
        if (tick % 60 == 0 && d.shardOn(Shard.KNOWLEDGE)) KnowledgeScan.scan(p, d, level);
        if (tick % 10 != 0) return;

        boolean day = isDay(level);

        if (d.on("light_vision") || d.on("shadow_vision") || d.on("color_vision")) {
            Fx.passive(p, Fx.NIGHT_VISION, 260, 0);
        }
        if (d.on("light_day") && day) {
            Fx.passive(p, Fx.REGENERATION, 40, 0);
            Fx.passive(p, Fx.SPEED, 40, 0);
        }
        if (d.on("shadow_night") && !day) {
            Fx.passive(p, Fx.REGENERATION, 40, 0);
            Fx.passive(p, Fx.SPEED, 40, 0);
        }

        if (d.on("color_blocks") && p.onGround()) {
            BlockPos pos = p.getOnPos();
            BlockState below = level.getBlockState(pos);
            int idx = ColorMap.colorIndex(below, level, pos);
            Holder<MobEffect> effect = ColorMap.effectFor(idx);
            if (effect != null) {
                Fx.passive(p, effect, 40, 0);
                int bit = 1 << ColorMap.baseIndex(idx);
                if ((d.palette() & bit) == 0) {
                    ShardData nd = d.withPalette(d.palette() | bit);
                    ModData.set(p, nd);
                    if (nd.palette() == 0xFFFF) {
                        Adv.grant(p, "palette");
                    }
                }
            }
        }

        if (d.on("blood_rage")) {
            float ratio = p.getHealth() / p.getMaxHealth();
            if (ratio <= 0.25F) {
                Fx.passive(p, Fx.REGENERATION, 40, 1);
                Fx.passive(p, Fx.STRENGTH, 40, 1);
            } else if (ratio <= 0.5F) {
                Fx.passive(p, Fx.REGENERATION, 40, 0);
                Fx.passive(p, Fx.STRENGTH, 40, 0);
            }
        }
    }

    /** Возвращает максимум здоровья Крови (в единицах здоровья, 2 = 1 сердце) до предела в 10 сердец. */
    public static void restoreCap(ServerPlayer p, float add) {
        ShardData d = ModData.get(p);
        if (d.bloodCap() >= ShardData.FULL_HEALTH) return;
        float cap = Math.min(ShardData.FULL_HEALTH, d.bloodCap() + add);
        ShardData nd = d.withBloodCap(cap);
        ModData.set(p, nd);
        applyBloodCap(p, nd);
        Abilities.bar(p, "Кровь: максимум здоровья " + (cap / 2.0F) + " сердец.", ChatFormatting.RED);
    }

    /** Применяет предел здоровья Крови как модификатор максимума здоровья. */
    public static void applyBloodCap(ServerPlayer p, ShardData d) {
        AttributeInstance inst = p.getAttribute(Attributes.MAX_HEALTH);
        if (inst == null) return;
        boolean on = d.on("blood_revive") && d.bloodCap() < ShardData.FULL_HEALTH - 0.001F;
        AttributeModifier current = inst.getModifier(BLOOD_MODIFIER);
        if (!on) {
            if (current != null) inst.removeModifier(BLOOD_MODIFIER);
            return;
        }
        double amount = d.bloodCap() - inst.getBaseValue();
        if (current == null || Math.abs(current.amount() - amount) > 1.0E-4) {
            inst.addOrReplacePermanentModifier(
                    new AttributeModifier(BLOOD_MODIFIER, amount, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    /** Следит, чтобы осколок существовал в одном экземпляре: лишние (скрафченные дубликаты) рассыпаются. */
    private static void scanItems(ServerPlayer p) {
        MinecraftServer server = ((ServerLevel) p.level()).getServer();
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            Shard s = Stamp.shardOf(st);
            if (s == null || Stamp.marked(st)) continue;
            if (ShardRegistry.claim(server, s)) {
                Stamp.mark(st);
            } else {
                inv.setItem(i, ItemStack.EMPTY);
                p.sendSystemMessage(Component.literal("Осколок «" + s.title
                        + "» уже существует в этом мире. Лишний предмет рассыпался.").withStyle(ChatFormatting.RED));
            }
        }
    }
}
