package ru.sudarev.archedius;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class ModEvents {
    private ModEvents() {}

    /** Окно «обмена ударами» для Тени: 200 тиков = 10 секунд. */
    private static final int EXCHANGE_WINDOW = 200;
    private static final int LIGHT_COOLDOWN = 1200;   // 60 с
    private static final int SHADOW_COOLDOWN = 1200;  // 60 с
    private static final int SPEAR_COOLDOWN = 100;    // 5 с

    /** lastHit[кто бил][кого бил] = тик сервера (для любых существ, не только игроков). */
    private static final Map<UUID, Map<UUID, Integer>> LAST_HIT = new HashMap<>();
    private static final List<Entity> HOMING = new ArrayList<>();
    private static final Map<UUID, Object[]> SPEAR_TARGETS = new HashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(ModEvents::onTick);

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer p = handler.getPlayer();
            ModNetworking.sync(p);
            ShardData d = ModData.get(p);
            if (!d.chosen() && d.powers() == 0) sendChoice(p, server);
            if (d.has(Shard.KNOWLEDGE)) PowerManager.grantRecipes(p);
            for (Shard s : Shard.values()) {
                if (d.has(s)) Adv.onGain(p, s);
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LAST_HIT.remove(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            LAST_HIT.clear();
            HOMING.clear();
            SPEAR_TARGETS.clear();
            Cooldowns.clear();
            FlightService.clear();
            Adv.forgetSession();
        });

        ServerLivingEntityEvents.ALLOW_DAMAGE.register(ModEvents::onDamage);
        ServerLivingEntityEvents.ALLOW_DEATH.register(ModEvents::onAllowDeath);
        ServerLivingEntityEvents.AFTER_DEATH.register(ModEvents::onAfterDeath);
        ServerEntityEvents.ENTITY_LOAD.register(ModEvents::onLoad);
        ServerEntityEvents.ENTITY_UNLOAD.register(ModEvents::onUnload);

        // Знание: добыча руд
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer sp) {
                String key = KnowledgeScan.oreKey(state.getBlock());
                if (key != null) KnowledgeScan.count(sp, "ore:" + key);
            }
        });

        // Копьё Архедиуса: Shift + ПКМ, бросок с молнией
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
            ItemStack st = player.getItemInHand(hand);
            if (Stamp.weapon(st, "ar_spear") && sp.isShiftKeyDown() && throwSpear(sp)) {
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }

    // ---------------------------------------------------------------- тик

    private static void onTick(MinecraftServer server) {
        int tick = server.getTickCount();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PowerTicker.tick(p, tick);
        }
        FlightService.tick(server);
        tickHoming();
        if (tick % 600 == 0) pruneHits(tick);
    }

    private static void tickHoming() {
        Iterator<Entity> it = HOMING.iterator();
        while (it.hasNext()) {
            Entity a = it.next();
            if (a.isRemoved() || a.getDeltaMovement().lengthSqr() < 0.01) {
                it.remove();
                continue;
            }
            ServerLevel lvl = (ServerLevel) a.level();
            Object owner = Refl.call(a, "getOwner");
            LivingEntity best = null;
            double bestDist = 25.0; // радиус 5 блоков
            for (LivingEntity t : lvl.getEntitiesOfClass(LivingEntity.class, a.getBoundingBox().inflate(5.0))) {
                if (t == owner || !t.isAlive()) continue;
                double dist = t.getBoundingBox().getCenter().distanceToSqr(a.position());
                if (dist < bestDist) {
                    bestDist = dist;
                    best = t;
                }
            }
            if (best != null) {
                Vec3 dir = best.getBoundingBox().getCenter().subtract(a.position()).normalize();
                double speed = Math.max(a.getDeltaMovement().length(), 1.2);
                a.setDeltaMovement(dir.scale(speed));
                a.hurtMarked = true;
            }
        }
    }

    private static void pruneHits(int now) {
        Iterator<Map.Entry<UUID, Map<UUID, Integer>>> it = LAST_HIT.entrySet().iterator();
        while (it.hasNext()) {
            Map<UUID, Integer> m = it.next().getValue();
            m.values().removeIf(t -> now - t > EXCHANGE_WINDOW);
            if (m.isEmpty()) it.remove();
        }
    }

    // ---------------------------------------------------------------- урон

    private static boolean hitBack(UUID victimId, UUID attackerId, int now) {
        Map<UUID, Integer> m = LAST_HIT.get(victimId);
        if (m == null) return false;
        Integer t = m.get(attackerId);
        return t != null && now - t <= EXCHANGE_WINDOW;
    }

    private static void strip(LivingEntity target) {
        for (MobEffectInstance e : new ArrayList<>(target.getActiveEffects())) {
            if (e.getEffect().value().isBeneficial()) target.removeEffect(e.getEffect());
        }
    }

    private static boolean onDamage(LivingEntity entity, DamageSource source, float amount) {
        if (amount <= 0.0F || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
        int now = ((ServerLevel) entity.level()).getServer().getTickCount();

        // Свет: защита при уроне (от любого источника)
        if (entity instanceof ServerPlayer victim) {
            ShardData vd = ModData.get(victim);
            if (vd.on("light_guard") && Cooldowns.ready(victim, "light_guard")) {
                Fx.passive(victim, Fx.RESISTANCE, 200, 1); // сопротивление II на 10 секунд
                Cooldowns.start(victim, "light_guard", LIGHT_COOLDOWN);
                Abilities.bar(victim, "Солнечная кора: сопротивление II на 10 секунд.", ChatFormatting.YELLOW);
                Adv.grant(victim, "solar_bark");
            }
        }

        if (source.getEntity() instanceof LivingEntity attacker && attacker != entity) {
            LAST_HIT.computeIfAbsent(attacker.getUUID(), k -> new HashMap<>()).put(entity.getUUID(), now);

            if (attacker instanceof ServerPlayer ap) {
                ShardData ad = ModData.get(ap);
                ItemStack hand = ap.getMainHandItem();

                // Посох Света: удар снимает положительные эффекты
                if (Stamp.weapon(hand, "ar_light") && ad.shardOn(Shard.LIGHT)) strip(entity);

                // Тень: слепота, слабость и иссушение после обмена ударами (игроки и мобы)
                if (ad.on("shadow_veil") && hitBack(entity.getUUID(), attacker.getUUID(), now)
                        && Cooldowns.ready(ap, "shadow_veil")) {
                    boolean sword = Stamp.weapon(hand, "ar_shadow");
                    double mult = sword ? 1.5 : 1.0;
                    int bonus = sword ? 1 : 0;
                    Fx.normal(entity, Fx.BLINDNESS, (int) (200 * mult), 2 + bonus);  // слепота III, 10 с
                    Fx.normal(entity, Fx.WEAKNESS, (int) (100 * mult), 1 + bonus);   // слабость II, 5 с
                    Fx.normal(entity, Fx.WITHER, (int) (40 * mult), bonus);          // иссушение, 2 с
                    Cooldowns.start(ap, "shadow_veil", SHADOW_COOLDOWN);
                    Abilities.bar(ap, "Теневой удар: цель ослеплена, ослаблена и иссушена.", ChatFormatting.DARK_PURPLE);
                }
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- смерть

    private static boolean onAllowDeath(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayer p)) return true;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;

        ShardData d = ModData.get(p);
        if (!d.on("blood_revive")) return true;
        if (d.bloodCap() <= ShardData.MIN_CAP + 0.001F) return true; // осталось полсердечка: настоящая смерть

        float newCap = Math.max(ShardData.MIN_CAP, d.bloodCap() / 2.0F);
        ShardData nd = d.withBloodCap(newCap);
        ModData.set(p, nd);
        PowerTicker.applyBloodCap(p, nd);

        p.setHealth(newCap);
        p.removeAllEffects();
        p.addEffect(new MobEffectInstance(Fx.REGENERATION, 900, 1));
        p.addEffect(new MobEffectInstance(Fx.ABSORPTION, 100, 1));
        p.addEffect(new MobEffectInstance(Fx.FIRE_RESISTANCE, 800, 0));
        ((ServerLevel) p.level()).broadcastEntityEvent(p, (byte) 35); // анимация тотема

        p.sendSystemMessage(Component.literal("Кровь возвращает вас к жизни. Максимум здоровья: "
                + (newCap / 2.0F) + " сердец.").withStyle(ChatFormatting.RED));
        Adv.grant(p, "not_finished");
        return false;
    }

    private static void dropItem(ServerPlayer victim, ItemStack stack) {
        ServerLevel level = (ServerLevel) victim.level();
        ItemEntity e = new ItemEntity(level, victim.getX(), victim.getY() + 0.5, victim.getZ(), stack);
        e.setDefaultPickUpDelay();
        level.addFreshEntity(e);
    }

    private static void onAfterDeath(LivingEntity entity, DamageSource source) {
        MinecraftServer server = ((ServerLevel) entity.level()).getServer();
        int now = server.getTickCount();

        ServerPlayer killer = null;
        if (source.getEntity() instanceof ServerPlayer kp && kp != entity) killer = kp;

        // Умер игрок
        if (entity instanceof ServerPlayer victim) {
            ShardData d = ModData.get(victim);
            if (killer != null && d.powers() != 0) {
                // PvP: осколки выпадают предметами (остаются занятыми), покупки остаются у игрока
                if (d.hasArchedius()) {
                    dropItem(victim, Stamp.newShard(Shard.ARCHEDIUS));
                } else {
                    for (Shard s : Shard.FIVE) {
                        if (d.has(s)) dropItem(victim, Stamp.newShard(s));
                    }
                }
                ModData.set(victim, d.clearedPowers());
            } else if (d.has(Shard.BLOOD)) {
                ModData.set(victim, d.withBloodCap(ShardData.FULL_HEALTH));
            }
        }

        // Спиральная кара: цель копья умерла
        Object[] spear = SPEAR_TARGETS.remove(entity.getUUID());
        if (spear != null && now - (Integer) spear[1] <= 100) {
            ServerPlayer thrower = server.getPlayerList().getPlayer((UUID) spear[0]);
            if (thrower != null) Adv.grant(thrower, "heavenly_wrath");
        }

        if (killer == null) return;
        ShardData kd = ModData.get(killer);

        // Знание: счётчик убийств
        if (kd.shardOn(Shard.KNOWLEDGE)) {
            String key = entity instanceof ServerPlayer ? "mob:player"
                    : "mob:" + BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            KnowledgeScan.count(killer, key);
        }
        // Топор Крови: убийство враждебного существа лечит 1 сердце
        if (Stamp.weapon(killer.getMainHandItem(), "ar_blood") && kd.shardOn(Shard.BLOOD)
                && entity.getType().getCategory() == MobCategory.MONSTER) {
            killer.heal(2.0F);
        }
        // Тень: убийство существа под её эффектами
        if (kd.has(Shard.SHADOW) && entity.hasEffect(Fx.BLINDNESS) && entity.hasEffect(Fx.WEAKNESS)) {
            Adv.grant(killer, "always_behind");
        }
    }

    // ---------------------------------------------------------------- сущности

    private static boolean holdsColorBow(ServerPlayer sp) {
        return Stamp.weapon(sp.getMainHandItem(), "ar_color") || Stamp.weapon(sp.getOffhandItem(), "ar_color");
    }

    private static void onLoad(Entity entity, ServerLevel world) {
        if (entity instanceof ItemEntity ie && Stamp.divine(ie.getItem())) {
            ie.setInvulnerable(true);   // не горит, не взрывается
            ie.setUnlimitedLifetime();  // не исчезает со временем
            return;
        }
        if (entity.getType() == EntityType.ARROW || entity.getType() == EntityType.SPECTRAL_ARROW) {
            Object owner = Refl.call(entity, "getOwner");
            if (owner instanceof ServerPlayer sp && holdsColorBow(sp) && ModData.get(sp).shardOn(Shard.COLOR)) {
                HOMING.add(entity);
            }
        }
    }

    private static void onUnload(Entity entity, ServerLevel world) {
        HOMING.remove(entity);
        Entity.RemovalReason reason = entity.getRemovalReason();
        boolean destroyed = reason != null && reason.shouldDestroy();

        // Брошенное зелье исцеления: вернуть сердца Крови всем рядом (радиус как у взрывного зелья)
        if (destroyed && entity.getType() == EntityType.SPLASH_POTION) {
            Object o = Refl.call(entity, "getItem");
            if (o instanceof ItemStack st) {
                PotionContents pc = st.get(DataComponents.POTION_CONTENTS);
                float add = 0.0F;
                if (pc != null && pc.is(Potions.HEALING)) add = 2.0F;
                else if (pc != null && pc.is(Potions.STRONG_HEALING)) add = 3.0F;
                if (add > 0.0F) {
                    AABB box = entity.getBoundingBox().inflate(4.0, 2.0, 4.0);
                    for (ServerPlayer p : world.getEntitiesOfClass(ServerPlayer.class, box)) {
                        if (ModData.get(p).on("blood_potions")) PowerTicker.restoreCap(p, add);
                    }
                }
            }
        }

        // Осколок-предмет уничтожен (упал в бездну или убит командой): осколок освобождается
        if (destroyed && entity instanceof ItemEntity ie) {
            ItemStack st = ie.getItem();
            Shard s = Stamp.shardOf(st);
            if (s != null && Stamp.marked(st) && !st.isEmpty()
                    && (reason == Entity.RemovalReason.KILLED || ie.getY() < world.getMinY())) {
                ShardRegistry.free(world.getServer(), s);
                world.getServer().getPlayerList().broadcastSystemMessage(
                        Component.literal("Осколок «" + s.title + "» уничтожен. Его можно создать снова.")
                                .withStyle(ChatFormatting.GOLD), false);
            }
        }
    }

    // ---------------------------------------------------------------- копьё

    private static boolean throwSpear(ServerPlayer sp) {
        ShardData d = ModData.get(sp);
        if (!d.shardOn(Shard.ARCHEDIUS)) return false;
        if (!Cooldowns.ready(sp, "spear")) {
            Abilities.bar(sp, "Копьё ещё возвращается.", ChatFormatting.GRAY);
            return true;
        }
        ServerLevel level = (ServerLevel) sp.level();
        Vec3 from = sp.getEyePosition();
        Vec3 look = sp.getLookAngle();
        double range = 40.0;
        BlockHitResult bh = level.clip(new ClipContext(from, from.add(look.scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        boolean blockHit = bh.getType() != HitResult.Type.MISS;
        double maxDist = blockHit ? from.distanceTo(bh.getLocation()) : range;

        LivingEntity target = null;
        for (double t = 1.5; t <= maxDist; t += 0.5) {
            Vec3 pt = from.add(look.scale(t));
            level.sendParticles(Abilities.dust(Abilities.COLOR_ARCHEDIUS, 1.2F), pt.x, pt.y, pt.z, 2, 0.05, 0.05, 0.05, 0.0);
            AABB box = new AABB(pt, pt).inflate(0.8);
            List<LivingEntity> list = level.getEntitiesOfClass(LivingEntity.class, box, e -> e != sp && e.isAlive());
            if (!list.isEmpty()) {
                target = list.get(0);
                break;
            }
        }
        Vec3 strike = target != null ? target.position() : (blockHit ? bh.getLocation() : null);
        Cooldowns.start(sp, "spear", SPEAR_COOLDOWN);
        if (strike == null) return true;

        if (strike.distanceTo(sp.position()) > 4.0) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
            if (bolt != null) {
                bolt.setPos(strike.x, strike.y, strike.z);
                bolt.setCause(sp);
                level.addFreshEntity(bolt);
            }
        }
        if (target != null) {
            SPEAR_TARGETS.put(target.getUUID(), new Object[]{sp.getUUID(), Cooldowns.now(sp)});
        }
        return true;
    }

    // ---------------------------------------------------------------- выбор осколка

    private static void sendChoice(ServerPlayer p, MinecraftServer server) {
        List<Shard> free = ShardRegistry.freeShards(server);
        if (free.isEmpty()) {
            p.sendSystemMessage(Component.literal("Все осколки Архедиуса уже заняты другими. Вы можете добыть силу в бою или собрать свой осколок.")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        p.sendSystemMessage(Component.literal("Выберите свой осколок Архедиуса (нажмите на название, затем Enter):")
                .withStyle(ChatFormatting.GOLD));
        MutableComponent line = Component.empty();
        for (Shard s : free) {
            MutableComponent button = Component.literal("[" + s.title + "] ")
                    .withStyle(style -> style
                            .withColor(ChatFormatting.AQUA)
                            .withClickEvent(new ClickEvent.SuggestCommand("/shard choose " + s.command)));
            line.append(button);
        }
        p.sendSystemMessage(line);
    }
}
