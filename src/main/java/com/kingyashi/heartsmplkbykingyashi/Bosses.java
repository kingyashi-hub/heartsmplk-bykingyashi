package com.kingyashi.heartsmplkbykingyashi;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/** The five bosses, built on enlarged vanilla mobs. */
final class Bosses {
    private static final String TAG = "heartsmp_boss";

    enum Move { LINE, METEORS, RING, WAVE, MARKS, PULL, SUMMON, CLONES, TELEPORT, RAGE, SHIELD, HEAL }

    enum Type {
        TITAN("Infernal Titan", "infernal_core", "Infernal Core", Heart.INFERNO, 500, 2.6, 12,
                Level.NETHER, "Nether", ChatFormatting.GOLD, BossEvent.BossBarColor.RED,
                BossEvent.BossBarOverlay.NOTCHED_6, new double[]{0.66, 0.30},
                new String[]{"Fire Wave", "Meteor Shower", "Lava Burst", "Infernal Rage", "Fire Resistance"},
                new Move[]{Move.LINE, Move.METEORS, Move.RING, Move.RAGE, Move.SHIELD}),
        LEVIATHAN("Abyssal Leviathan", "abyssal_core", "Abyssal Core", Heart.ABYSS, 450, 3.6, 10,
                Level.OVERWORLD, "Overworld", ChatFormatting.AQUA, BossEvent.BossBarColor.BLUE,
                BossEvent.BossBarOverlay.NOTCHED_12, new double[]{0.66, 0.33},
                new String[]{"Tsunami", "Whirlpool", "Water Prison", "Deep Roar", "Underwater Regeneration"},
                new Move[]{Move.WAVE, Move.PULL, Move.MARKS, Move.RING, Move.HEAL}),
        GUARDIAN("Soul Guardian", "soul_core", "Soul Core", Heart.SOUL, 400, 1.25, 9,
                Level.OVERWORLD, "Overworld", ChatFormatting.DARK_AQUA, BossEvent.BossBarColor.PURPLE,
                BossEvent.BossBarOverlay.NOTCHED_10, new double[]{0.66, 0.33},
                new String[]{"Soul Drain", "Shadow Teleport", "Soul Explosion", "Phantom Summon", "Soul Shield"},
                new Move[]{Move.LINE, Move.TELEPORT, Move.WAVE, Move.SUMMON, Move.SHIELD}),
        ARCANIST("Ancient Arcanist", "arcane_core", "Arcane Core", Heart.ARCANE, 350, 1.5, 8,
                Level.OVERWORLD, "Overworld", ChatFormatting.YELLOW, BossEvent.BossBarColor.YELLOW,
                BossEvent.BossBarOverlay.NOTCHED_20, new double[]{0.66, 0.33},
                new String[]{"Arcane Bolt", "Gravity Field", "Magic Clone", "Healing Spell", "Rune Storm"},
                new Move[]{Move.LINE, Move.PULL, Move.CLONES, Move.HEAL, Move.METEORS}),
        EMPEROR("Void Emperor", "void_core", "Void Core", Heart.VOID, 800, 3.1, 16,
                Level.END, "End", ChatFormatting.LIGHT_PURPLE, BossEvent.BossBarColor.PINK,
                BossEvent.BossBarOverlay.PROGRESS, new double[]{0.75, 0.50, 0.25},
                new String[]{"Void Rift", "Dark Pulse", "Void Clone", "Dimension Shift", "Emperor's Awakening"},
                new Move[]{Move.PULL, Move.WAVE, Move.CLONES, Move.TELEPORT, Move.RAGE});

        final String title, coreId, coreName, dimensionName;
        final Heart reward;
        final double health, scale;
        final float damage;
        final ResourceKey<Level> dimension;
        final ChatFormatting chat;
        final BossEvent.BossBarColor color;
        final BossEvent.BossBarOverlay overlay;
        final double[] thresholds;
        final String[] names;
        final Move[] moves;

        Type(String title, String coreId, String coreName, Heart reward, double health, double scale, float damage,
             ResourceKey<Level> dimension, String dimensionName, ChatFormatting chat, BossEvent.BossBarColor color,
             BossEvent.BossBarOverlay overlay, double[] thresholds, String[] names, Move[] moves) {
            this.title = title;
            this.coreId = coreId;
            this.coreName = coreName;
            this.reward = reward;
            this.health = health;
            this.scale = scale;
            this.damage = damage;
            this.dimension = dimension;
            this.dimensionName = dimensionName;
            this.chat = chat;
            this.color = color;
            this.overlay = overlay;
            this.thresholds = thresholds;
            this.names = names;
            this.moves = moves;
        }

        String id() { return name().toLowerCase(Locale.ROOT); }

        EntityType<? extends Mob> body() {
            return switch (this) {
                case TITAN -> EntityType.HUSK;
                case LEVIATHAN -> EntityType.ELDER_GUARDIAN;
                case GUARDIAN -> EntityType.WITHER_SKELETON;
                case ARCANIST -> EntityType.EVOKER;
                case EMPEROR -> EntityType.VINDICATOR;
            };
        }

        EntityType<? extends Mob> minion() {
            return switch (this) {
                case TITAN -> EntityType.BLAZE;
                case LEVIATHAN -> EntityType.DROWNED;
                case GUARDIAN, ARCANIST -> EntityType.VEX;
                case EMPEROR -> EntityType.ENDERMITE;
            };
        }

        EntityType<? extends Mob> cloneBody() {
            return this == ARCANIST ? EntityType.ILLUSIONER : EntityType.VINDICATOR;
        }

        SimpleParticleType particle() {
            return switch (this) {
                case TITAN -> ParticleTypes.FLAME;
                case LEVIATHAN -> ParticleTypes.SPLASH;
                case GUARDIAN -> ParticleTypes.SOUL_FIRE_FLAME;
                case ARCANIST -> ParticleTypes.END_ROD;
                case EMPEROR -> ParticleTypes.REVERSE_PORTAL;
            };
        }

        Holder<MobEffect> curse() {
            return switch (this) {
                case TITAN -> MobEffects.WEAKNESS;
                case LEVIATHAN -> MobEffects.SLOWNESS;
                case GUARDIAN -> MobEffects.WITHER;
                case ARCANIST -> MobEffects.LEVITATION;
                case EMPEROR -> MobEffects.DARKNESS;
            };
        }

        SoundEvent sound() {
            return switch (this) {
                case TITAN -> SoundEvents.BLAZE_SHOOT;
                case LEVIATHAN -> SoundEvents.ELDER_GUARDIAN_CURSE;
                case GUARDIAN -> SoundEvents.WITHER_SHOOT;
                case ARCANIST -> SoundEvents.EVOKER_CAST_SPELL;
                case EMPEROR -> SoundEvents.ENDERMAN_TELEPORT;
            };
        }

        Item bonusLoot() {
            return switch (this) {
                case TITAN -> Items.NETHERITE_SCRAP;
                case LEVIATHAN -> Items.HEART_OF_THE_SEA;
                case GUARDIAN -> Items.ECHO_SHARD;
                case ARCANIST -> Items.ENCHANTED_GOLDEN_APPLE;
                case EMPEROR -> Items.NETHER_STAR;
            };
        }
    }

    static Type forHeart(Heart h) {
        for (Type t : Type.values()) if (t.reward == h) return t;
        return null;
    }

    /** A marked area that hurts when its warning ends. */
    private record Strike(long time, Vec3 pos, double radius, boolean jumpable) {}

    private static final class Fight {
        final Type type;
        final Mob mob;
        final Vec3 home;
        final ServerBossEvent bar;
        final Map<UUID, Float> damage = new HashMap<>();
        final List<Strike> strikes = new ArrayList<>();
        final List<Mob> minions = new ArrayList<>();
        int phase = 1, attack, emptyTicks;

        Fight(Type type, Mob mob) {
            this.type = type;
            this.mob = mob;
            this.home = mob.position();
            this.bar = new ServerBossEvent(
                    Component.literal("\u2620 " + type.title + " \u2620").withStyle(type.chat, ChatFormatting.BOLD),
                    type.color, type.overlay);
        }
    }

    private static final Map<UUID, Fight> FIGHTS = new HashMap<>();
    private static final Map<Type, Long> READY_AT = new EnumMap<>(Type.class);

    static void register() {
        NeoForge.EVENT_BUS.addListener(Bosses::tick);
        NeoForge.EVENT_BUS.addListener(Bosses::damaged);
        NeoForge.EVENT_BUS.addListener(Bosses::died);
        NeoForge.EVENT_BUS.addListener(Bosses::commands);
        // A boss never survives a restart or a chunk unload as an ordinary mob.
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent e) -> {
            if (e.loadedFromDisk() && e.getEntity().getPersistentData().contains(TAG)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            FIGHTS.clear();
            READY_AT.clear();
        });
    }

    private static boolean alive(Type type) {
        return FIGHTS.values().stream().anyMatch(f -> f.type == type);
    }

    /** Returns why the core cannot be used, or null once the boss has been summoned. */
    static String summonWithCore(ServerPlayer p, Type type) {
        ServerLevel level = p.level();
        if (level.dimension() != type.dimension) return "This core only works in the " + type.dimensionName + ".";
        if (alive(type)) return "The " + type.title + " is already awake.";
        if (level.getGameTime() < READY_AT.getOrDefault(type, 0L)) return "The " + type.title + " is still resting.";
        Vec3 look = p.getLookAngle();
        Vec3 pos = p.position().add(look.x * 5, 0, look.z * 5);
        return spawn(level, type, pos) ? null : "The summoning failed.";
    }

    private static void set(Mob mob, Holder<Attribute> attribute, double value) {
        var instance = mob.getAttribute(attribute);
        if (instance != null) instance.setBaseValue(value);
    }

    private static List<ServerPlayer> near(ServerLevel level, Vec3 pos, double range) {
        return level.players().stream()
                .filter(p -> p.isAlive() && !p.isSpectator() && p.position().distanceToSqr(pos) < range * range)
                .toList();
    }

    private static boolean spawn(ServerLevel level, Type type, Vec3 pos) {
        if (alive(type)) return false;
        Mob mob = type.body().create(level, EntitySpawnReason.COMMAND);
        if (mob == null) return false;
        mob.snapTo(pos.x, pos.y, pos.z);
        int players = Math.max(1, near(level, pos, 48).size());
        set(mob, Attributes.MAX_HEALTH, Math.min(1024, type.health * (1 + 0.4 * (players - 1))));
        set(mob, Attributes.SCALE, type.scale);
        set(mob, Attributes.ATTACK_DAMAGE, type.damage);
        set(mob, Attributes.FOLLOW_RANGE, 48);
        set(mob, Attributes.KNOCKBACK_RESISTANCE, 1);
        mob.setHealth(mob.getMaxHealth());
        mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, -1, 0));
        if (type == Type.GUARDIAN) mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
        if (type == Type.EMPEROR) mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_AXE));
        mob.setCustomName(Component.literal(type.title).withStyle(type.chat));
        mob.setPersistenceRequired();
        mob.getPersistentData().putString(TAG, type.id());
        level.addFreshEntity(mob);
        FIGHTS.put(mob.getUUID(), new Fight(type, mob));
        level.getServer().getPlayerList().broadcastSystemMessage(Style.prefix().append(
                Component.literal("\u2620 The " + type.title + " has awakened! \u2620")
                        .withStyle(type.chat, ChatFormatting.BOLD)), false);
        level.playSound(null, BlockPos.containing(pos), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 3, 0.8F);
        return true;
    }

    private static void end(Fight f) {
        f.bar.removeAllPlayers();
        f.minions.forEach(Mob::discard);
    }

    private static int phaseOf(Fight f) {
        double fraction = f.mob.getHealth() / f.mob.getMaxHealth();
        int phase = 1;
        for (double t : f.type.thresholds) if (fraction <= t) phase++;
        return phase;
    }

    private static void tick(ServerTickEvent.Post event) {
        for (Iterator<Fight> it = FIGHTS.values().iterator(); it.hasNext(); ) {
            Fight f = it.next();
            if (f.mob.isRemoved() || !(f.mob.level() instanceof ServerLevel level)) {
                end(f);
                it.remove();
                continue;
            }
            long now = level.getGameTime();
            var players = near(level, f.home, 48);
            f.emptyTicks = players.isEmpty() ? f.emptyTicks + 1 : 0;
            if (f.emptyTicks > 600) {
                f.mob.discard();
                continue;
            }
            f.bar.setProgress(Math.max(0, Math.min(1, f.mob.getHealth() / f.mob.getMaxHealth())));
            for (ServerPlayer p : level.players()) {
                if (players.contains(p)) f.bar.addPlayer(p); else f.bar.removePlayer(p);
            }
            if (f.type == Type.LEVIATHAN && now % 20 == 0 && f.mob.isInWater()) f.mob.heal(f.mob.getMaxHealth() * 0.006F);
            resolve(level, f, now);

            var targets = players.stream().filter(p -> !p.isCreative()).toList();
            if (targets.isEmpty()) continue;
            ServerPlayer target = targets.get(f.mob.getRandom().nextInt(targets.size()));
            if (now % 100 == 0) f.mob.setTarget(target);
            // Arena limit: the boss cannot be led away.
            if (f.mob.position().distanceTo(f.home) > 32) f.mob.snapTo(f.home.x, f.home.y, f.home.z);

            int phase = phaseOf(f);
            if (phase > f.phase) {
                f.phase = phase;
                players.forEach(p -> p.displayClientMessage(Component.literal("\u2726 " + f.type.title
                        + " - phase " + f.phase + " \u2726").withStyle(f.type.chat, ChatFormatting.BOLD), true));
                level.playSound(null, f.mob.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1, 1.2F);
                // Rage below 30% (Titan) and the final phase below 25% (Emperor) are the last phase.
                if (phase == f.type.thresholds.length + 1) {
                    f.mob.addEffect(new MobEffectInstance(MobEffects.SPEED, -1, 1));
                    f.mob.addEffect(new MobEffectInstance(MobEffects.STRENGTH, -1, 0));
                }
                if (f.type == Type.GUARDIAN) summon(level, f, target);
            }
            if (now % Math.max(40, 110 - f.phase * 15) == 0) {
                int index = f.attack++ % 5;
                players.forEach(p -> p.displayClientMessage(
                        Component.literal("\u26A0 " + f.type.names[index] + " \u26A0").withStyle(f.type.chat, ChatFormatting.BOLD), true));
                level.playSound(null, f.mob.blockPosition(), f.type.sound(), SoundSource.HOSTILE, 2, 0.7F);
                perform(level, f, f.type.moves[index], target, targets, now);
            }
        }
    }

    private static void perform(ServerLevel level, Fight f, Move move, ServerPlayer target, List<ServerPlayer> targets, long now) {
        Vec3 boss = f.mob.position();
        switch (move) {
            // Shockwave: jump over it.
            case RING -> f.strikes.add(new Strike(now + 30, boss, 6 + f.phase, true));
            // Huge wave: run out of its reach.
            case WAVE -> f.strikes.add(new Strike(now + 45, boss, 9 + f.phase, false));
            // A mark under every player: step away.
            case MARKS -> targets.forEach(p -> f.strikes.add(new Strike(now + 35, p.position(), 3, false)));
            // A line of blasts toward one player: step aside.
            case LINE -> {
                Vec3 step = target.position().subtract(boss).normalize().scale(3);
                for (int i = 1; i <= 8; i++) f.strikes.add(new Strike(now + 25 + i * 3, boss.add(step.scale(i)), 2, false));
            }
            // Falling projectiles around the players.
            case METEORS -> targets.forEach(p -> {
                for (int i = 0; i < 3; i++) {
                    Vec3 spot = p.position().add((f.mob.getRandom().nextDouble() - 0.5) * 12, 0, (f.mob.getRandom().nextDouble() - 0.5) * 12);
                    f.strikes.add(new Strike(now + 30 + i * 10, spot, 2.5, false));
                }
            });
            // Drags players in, then slams.
            case PULL -> {
                for (ServerPlayer p : near(level, boss, 24)) {
                    Vec3 in = boss.subtract(p.position()).normalize().scale(1.1);
                    p.push(in.x, 0.35, in.z);
                    p.hurtMarked = true;
                }
                f.strikes.add(new Strike(now + 45, boss, 6, false));
            }
            case SUMMON -> summon(level, f, target);
            case CLONES -> {
                f.minions.removeIf(m -> !m.isAlive());
                for (int i = 0; i < 2 && f.minions.size() < 6; i++) {
                    Mob clone = f.type.cloneBody().create(level, EntitySpawnReason.MOB_SUMMONED);
                    if (clone == null) return;
                    clone.snapTo(target.getX() + (i == 0 ? 3 : -3), target.getY(), target.getZ());
                    set(clone, Attributes.MAX_HEALTH, 30);
                    set(clone, Attributes.SCALE, f.type.scale * 0.5);
                    clone.setHealth(30);
                    clone.setCustomName(Component.literal(f.type == Type.ARCANIST ? "Illusion" : "Void Clone")
                            .withStyle(f.type.chat));
                    if (f.type == Type.EMPEROR) clone.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
                    clone.setTarget(target);
                    level.addFreshEntity(clone);
                    f.minions.add(clone);
                }
            }
            case TELEPORT -> {
                f.mob.snapTo(target.getX() + 2, target.getY(), target.getZ() + 2);
                f.strikes.add(new Strike(now + 25, f.mob.position(), 5, true));
            }
            case RAGE -> {
                f.mob.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 160, 1));
                f.mob.addEffect(new MobEffectInstance(MobEffects.SPEED, 160, 1));
            }
            case SHIELD -> f.mob.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 2));
            case HEAL -> f.mob.heal(f.mob.getMaxHealth() * (f.mob.isInWater() ? 0.05F : 0.025F));
        }
    }

    private static void resolve(ServerLevel level, Fight f, long now) {
        for (Iterator<Strike> it = f.strikes.iterator(); it.hasNext(); ) {
            Strike s = it.next();
            Vec3 c = s.pos();
            if (now < s.time()) {
                if (now % 4 == 0) {
                    for (int i = 0; i < 24; i++) {
                        double angle = i * Math.PI / 12;
                        level.sendParticles(f.type.particle(), c.x + Math.cos(angle) * s.radius(), c.y + 0.2,
                                c.z + Math.sin(angle) * s.radius(), 1, 0, 0, 0, 0);
                    }
                }
                continue;
            }
            level.sendParticles(f.type.particle(), c.x, c.y + 0.5, c.z, 80, s.radius() / 2, 0.5, s.radius() / 2, 0.1);
            level.playSound(null, BlockPos.containing(c), f.type.sound(), SoundSource.HOSTILE, 1, 0.6F);
            for (ServerPlayer p : near(level, c, s.radius())) {
                if (s.jumpable() && !p.onGround()) continue;
                if (p.hurtServer(level, level.damageSources().mobAttack(f.mob), f.type.damage)) {
                    p.addEffect(new MobEffectInstance(f.type.curse(), 60, 0));
                    if (f.type == Type.TITAN) p.igniteForSeconds(4);
                    if (f.type == Type.GUARDIAN) f.mob.heal(4);
                }
            }
            it.remove();
        }
    }

    private static void summon(ServerLevel level, Fight f, ServerPlayer target) {
        f.minions.removeIf(m -> !m.isAlive());
        for (int i = 0; i < f.phase + 1 && f.minions.size() < 6; i++) {
            Mob m = f.type.minion().create(level, EntitySpawnReason.MOB_SUMMONED);
            if (m == null) return;
            m.snapTo(f.mob.getX() + i - 1, f.mob.getY() + 1, f.mob.getZ() + 2);
            m.setTarget(target);
            level.addFreshEntity(m);
            f.minions.add(m);
        }
    }

    private static void damaged(LivingDamageEvent.Post event) {
        Fight f = FIGHTS.get(event.getEntity().getUUID());
        if (f != null && event.getSource().getEntity() instanceof ServerPlayer p) {
            f.damage.merge(p.getUUID(), event.getNewDamage(), Float::sum);
        }
    }

    private static void died(LivingDeathEvent event) {
        Fight f = FIGHTS.remove(event.getEntity().getUUID());
        if (f == null || !(f.mob.level() instanceof ServerLevel level)) return;
        end(f);
        var server = level.getServer();
        READY_AT.put(f.type, level.getGameTime() + 20 * 60 * 30);
        level.sendParticles(ParticleTypes.EXPLOSION, f.mob.getX(), f.mob.getY() + 2, f.mob.getZ(), 40, 2, 2, 2, 0);
        Registry registry = Registry.get(server);
        // Each player can win each boss heart only once.
        ServerPlayer winner = f.damage.entrySet().stream()
                .sorted(Map.Entry.<UUID, Float>comparingByValue().reversed())
                .map(e -> server.getPlayerList().getPlayer(e.getKey()))
                .filter(p -> p != null && !registry.had(p, f.type.reward)).findFirst().orElse(null);
        Component result = Component.literal("The " + f.type.title + " was defeated!").withStyle(f.type.chat, ChatFormatting.BOLD);
        if (winner != null && registry.entry(f.type.reward) == null) {
            registry.assign(server, f.type.reward, winner);
            result = result.copy().append(Component.literal("  " + winner.getGameProfile().name() + " won the "
                    + f.type.reward.title() + "!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
        server.getPlayerList().broadcastSystemMessage(Style.prefix().append(result), false);
        for (ItemStack loot : List.of(new ItemStack(Items.DIAMOND, 8), new ItemStack(f.type.bonusLoot(), 2))) {
            level.addFreshEntity(new ItemEntity(level, f.mob.getX(), f.mob.getY() + 1, f.mob.getZ(), loot));
        }
    }

    private static void commands(RegisterCommandsEvent event) {
        var list = Commands.literal("bosses").executes(c -> {
            c.getSource().sendSystemMessage(Style.msg("Bosses", ChatFormatting.GOLD));
            for (Type t : Type.values()) {
                c.getSource().sendSystemMessage(Component.literal(" \u2620 " + t.title).withStyle(t.chat, ChatFormatting.BOLD)
                        .append(Component.literal("  " + t.dimensionName + " | " + t.coreName + " | "
                                + t.reward.title() + (alive(t) ? " | AWAKE" : "")).withStyle(ChatFormatting.GRAY)));
            }
            return 1;
        });
        java.util.function.Predicate<CommandSourceStack> admin = Commands.hasPermission(Commands.LEVEL_GAMEMASTERS);
        var boss = Commands.literal("boss").requires(admin);
        for (String action : new String[]{"spawn", "remove"}) {
            boss.then(Commands.literal(action).then(Commands.argument("boss", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Type.values()).map(Type::id), b))
                    .executes(c -> {
                        Type t = byId(StringArgumentType.getString(c, "boss"));
                        if (t == null) return fail(c);
                        if (action.equals("remove")) {
                            FIGHTS.values().stream().filter(f -> f.type == t).forEach(f -> f.mob.discard());
                            return 1;
                        }
                        return spawn(c.getSource().getLevel(), t, c.getSource().getPosition()) ? 1 : 0;
                    })));
        }
        boss.then(Commands.literal("core").then(Commands.argument("player", EntityArgument.player())
                .then(Commands.argument("boss", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Type.values()).map(Type::id), b))
                        .executes(c -> {
                            Type t = byId(StringArgumentType.getString(c, "boss"));
                            if (t == null) return fail(c);
                            EntityArgument.getPlayer(c, "player").getInventory().add(new ItemStack(HeartSmp.CORES.get(t).get()));
                            return 1;
                        }))));
        event.getDispatcher().register(Commands.literal("uh").then(list).then(boss));
    }

    private static Type byId(String id) {
        for (Type t : Type.values()) if (t.id().equals(id)) return t;
        return null;
    }

    private static int fail(com.mojang.brigadier.context.CommandContext<CommandSourceStack> c) {
        c.getSource().sendSystemMessage(Style.msg("Unknown boss.", ChatFormatting.RED));
        return 0;
    }
}
