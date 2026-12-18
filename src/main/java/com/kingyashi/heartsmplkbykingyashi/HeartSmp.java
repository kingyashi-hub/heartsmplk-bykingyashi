package com.kingyashi.heartsmplkbykingyashi;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Arrays;
import java.util.EnumMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.Map;

@Mod(HeartSmp.MOD_ID)
public class HeartSmp {
    public static final String MOD_ID = "heartsmplkbykingyashi";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final Map<Heart, DeferredItem<HeartItem>> HEARTS = new EnumMap<>(Heart.class);
    static final Map<Bosses.Type, DeferredItem<CoreItem>> CORES = new EnumMap<>(Bosses.Type.class);

    static {
        for (Bosses.Type t : Bosses.Type.values()) {
            CORES.put(t, ITEMS.registerItem(t.coreId, p -> new CoreItem(t, p),
                    p -> p.stacksTo(16).rarity(Rarity.EPIC)
                            .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)));
        }
        for (Heart h : Heart.values()) {
            HEARTS.put(h, ITEMS.registerItem(h.id() + "_heart", p -> new HeartItem(h, p),
                    p -> p.stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
        }
    }

    public HeartSmp(IEventBus modBus) {
        ITEMS.register(modBus);
        Bosses.register();
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1")
                .playToServer(UseAbility.TYPE, UseAbility.CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer p) use(p, payload.slot());
                }));
        NeoForge.EVENT_BUS.addListener(this::commands);
        NeoForge.EVENT_BUS.addListener(this::joined);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::incoming);
        NeoForge.EVENT_BUS.addListener(this::dealt);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::death);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> Abilities.COOLDOWNS.clear());
    }

    private static boolean owns(ServerPlayer p, Heart h) {
        return Registry.get(p.level().getServer()).owns(p, h);
    }

    private void joined(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var server = p.level().getServer();
        Registry registry = Registry.get(server);
        if (!registry.owned(p).isEmpty()) return;
        var free = new java.util.ArrayList<Heart>();
        for (Heart h : Heart.values()) if (!h.boss() && registry.entry(h) == null) free.add(h);
        if (free.isEmpty() || !registry.firstHeart(server, p)) return;
        Heart h = free.get(p.getRandom().nextInt(free.size()));
        registry.assign(server, h, p);
        p.sendSystemMessage(Style.prefix().append(Component.literal("You received the " + h.title() + "! ")
                .withStyle(h.color(), ChatFormatting.BOLD)).append(Component.literal("F and G use it, R switches hearts.")
                .withStyle(ChatFormatting.GRAY)));
    }

    private static final net.minecraft.resources.Identifier HEALTH_ID =
            net.minecraft.resources.Identifier.fromNamespaceAndPath(MOD_ID, "heart_health");

    private void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !p.isAlive()) return;
        // Every heart adds 5 maximum health (2.5 hearts).
        var health = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        int count = Registry.get(p.level().getServer()).owned(p).size();
        if (health != null) {
            double before = p.getMaxHealth();
            if (count == 0) {
                health.removeModifier(HEALTH_ID);
            } else {
                health.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                        HEALTH_ID, 5.0 * count, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
            }
            if (p.getMaxHealth() > before) p.heal((float) (p.getMaxHealth() - before));
        }
        if (owns(p, Heart.DIAMOND)) Abilities.buff(p, MobEffects.RESISTANCE, 3, 0);
        if (owns(p, Heart.STRENGTH)) Abilities.buff(p, MobEffects.STRENGTH, 3, 0);
        if (owns(p, Heart.FIRE) || owns(p, Heart.INFERNO)) Abilities.buff(p, MobEffects.FIRE_RESISTANCE, 3, 0);
        if (owns(p, Heart.LIGHTNING)) Abilities.buff(p, MobEffects.SPEED, 3, 0);
        if (owns(p, Heart.NATURE)) Abilities.buff(p, MobEffects.REGENERATION, 3, 0);
        if (owns(p, Heart.ABYSS)) Abilities.buff(p, MobEffects.WATER_BREATHING, 3, 0);
        if (owns(p, Heart.SHADOW) && p.isShiftKeyDown()) Abilities.buff(p, MobEffects.INVISIBILITY, 2, 0);
        // Temporary powers: 6 seconds out of every 20.
        if (p.tickCount % 400 == 0) {
            if (owns(p, Heart.SOUL)) Abilities.buff(p, MobEffects.REGENERATION, 6, 1);
            if (owns(p, Heart.ARCANE)) Abilities.buff(p, MobEffects.SPEED, 6, 1);
            if (owns(p, Heart.VOID)) Abilities.buff(p, MobEffects.RESISTANCE, 6, 1);
        }
    }

    private void incoming(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var s = event.getSource();
        if (s.is(DamageTypes.FALL) && owns(p, Heart.AIR)
                || s.is(DamageTypes.ENDER_PEARL) && owns(p, Heart.ENDER)
                || s.is(DamageTypes.FREEZE) && owns(p, Heart.ICE)
                || s.is(DamageTypes.LIGHTNING_BOLT) && owns(p, Heart.LIGHTNING)) {
            event.setCanceled(true);
        } else if (s.is(DamageTypeTags.IS_EXPLOSION) && owns(p, Heart.CREEPER)) {
            event.setAmount(event.getAmount() * 0.5F);
        }
    }

    private void dealt(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof ServerPlayer p && p != event.getEntity() && owns(p, Heart.VAMPIRE)) {
            p.heal(event.getNewDamage() * 0.15F);
        }
    }

    private void death(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer victim)) return;
        Registry registry = Registry.get(victim.level().getServer());
        for (Heart h : Heart.values()) if (registry.owns(victim, h)) drop(victim, h);
    }

    private static boolean drop(ServerPlayer p, Heart h) {
        if (h == null) return false;
        var server = p.level().getServer();
        String serial = Registry.get(server).release(server, h);
        ItemEntity item = new ItemEntity(p.level(), p.getX(), p.getY() + 0.5, p.getZ(), HEARTS.get(h).get().stack(serial));
        item.setUnlimitedLifetime();
        item.setInvulnerable(true);
        item.setPickUpDelay(60);
        p.level().addFreshEntity(item);
        server.getPlayerList().broadcastSystemMessage(Style.prefix().append(Component.literal(
                p.getGameProfile().name() + " dropped the " + h.title() + "!").withStyle(h.color(), ChatFormatting.BOLD)), false);
        return true;
    }

    private static void use(ServerPlayer p, int slot) {
        if (!p.isAlive() || p.isSpectator() || slot < 1 || slot > 3) return;
        if (slot == 3) {
            switchHeart(p);
            return;
        }
        Heart h = Registry.get(p.level().getServer()).active(p);
        if (h == null) {
            p.displayClientMessage(Style.msg("You have no heart.", ChatFormatting.RED), true);
            return;
        }
        long left = Abilities.cast(p, h, slot);
        String name = slot == 1 ? h.first : h.second;
        p.displayClientMessage(left == 0
                ? Component.literal("\u2726 " + name + " \u2726").withStyle(h.color(), ChatFormatting.BOLD)
                : Component.literal(name + " ready in " + left + "s").withStyle(ChatFormatting.GRAY), true);
    }

    private static void switchHeart(ServerPlayer p) {
        var server = p.level().getServer();
        Registry registry = Registry.get(server);
        var mine = registry.owned(p);
        if (mine.isEmpty()) {
            p.displayClientMessage(Component.literal("You have no heart."), true);
            return;
        }
        Heart next = mine.get((mine.indexOf(registry.active(p)) + 1) % mine.size());
        registry.select(server, p, next);
        p.displayClientMessage(Component.literal("\u2764 " + next.title()).withStyle(next.color(), ChatFormatting.BOLD)
                .append(Component.literal("   [F] " + next.first + "   [G] " + next.second).withStyle(ChatFormatting.GRAY)), true);
    }

    private static final int[] STARTER_SLOTS = {10, 11, 12, 13, 14, 15, 16, 20, 21, 22, 23};
    private static final int[] BOSS_SLOTS = {38, 39, 40, 41, 42};

    private static ItemStack filler(Item pane) {
        ItemStack stack = new ItemStack(pane);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
        return stack;
    }

    private static ItemStack icon(Heart h, Registry registry, ServerPlayer viewer) {
        ItemStack icon = new ItemStack(HEARTS.get(h).get());
        var e = registry.entry(h);
        var lore = new java.util.ArrayList<Component>();
        lore.add(Style.line(h.boss() ? "\u2620 Boss heart" : "\u2726 Starter heart",
                h.boss() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GREEN));
        lore.add(Style.rule());
        lore.add(Style.line("\u2726 Passive: " + h.passive, ChatFormatting.WHITE));
        lore.add(Style.line("[F] " + h.first, ChatFormatting.AQUA));
        lore.add(Style.line("[G] " + h.second, ChatFormatting.AQUA));
        lore.add(Style.line("\u2764 +5 max health", ChatFormatting.RED));
        Bosses.Type boss = Bosses.forHeart(h);
        if (boss != null) {
            lore.add(Style.rule());
            lore.add(Style.line("Boss: " + boss.title, boss.chat));
            lore.add(Style.line("Dimension: " + boss.dimensionName, ChatFormatting.GRAY));
            lore.add(Style.line("Summon: " + boss.coreName, ChatFormatting.GRAY));
        }
        lore.add(Style.rule());
        lore.add(e == null ? Style.line("\u2714 Available", ChatFormatting.GREEN, ChatFormatting.BOLD)
                : e.owner().isEmpty() ? Style.line("\u26A0 Dropped - claim it from the ground", ChatFormatting.YELLOW)
                : Style.line("\u2716 Taken by " + e.ownerName(), ChatFormatting.RED, ChatFormatting.BOLD));
        if (registry.owns(viewer, h)) {
            lore.add(Style.line(registry.active(viewer) == h ? "\u27A4 Selected for F and G" : "\u27A4 Click to select for F and G",
                    ChatFormatting.GOLD));
            icon.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
        icon.set(DataComponents.CUSTOM_NAME, Style.line("\u2764 " + h.title(), h.color(), ChatFormatting.BOLD));
        icon.set(DataComponents.LORE, new ItemLore(lore));
        return icon;
    }

    private static int menu(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer viewer = c.getSource().getPlayerOrException();
        var server = c.getSource().getServer();
        Registry registry = Registry.get(server);
        SimpleContainer box = new SimpleContainer(45);
        for (int i = 0; i < 45; i++) box.setItem(i, filler(i < 9 || i > 35 ? Items.PURPLE_STAINED_GLASS_PANE : Items.BLACK_STAINED_GLASS_PANE));
        Map<Integer, Heart> slots = new java.util.HashMap<>();
        int starters = 0, bosses = 0;
        for (Heart h : Heart.values()) {
            int slot = h.boss() ? BOSS_SLOTS[bosses++] : STARTER_SLOTS[starters++];
            slots.put(slot, h);
            box.setItem(slot, icon(h, registry, viewer));
        }
        viewer.openMenu(new SimpleMenuProvider((id, inventory, player) -> new ViewMenu(id, inventory, box, 5, slot -> {
            Heart picked = slots.get(slot);
            Registry current = Registry.get(server);
            if (picked == null || !current.owns(viewer, picked)) return;
            current.select(server, viewer, picked);
            viewer.sendSystemMessage(Style.prefix().append(Component.literal("F and G now use the " + picked.title() + ".")
                    .withStyle(picked.color())));
        }), Style.title()));
        return 1;
    }

    private interface HeartCommand {
        int run(CommandContext<CommandSourceStack> c, Heart h) throws CommandSyntaxException;
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> heartArg() {
        return Commands.argument("heart", StringArgumentType.word()).suggests((c, b) ->
                SharedSuggestionProvider.suggest(Arrays.stream(Heart.values()).map(Heart::id), b));
    }

    private static int withHeart(CommandContext<CommandSourceStack> c, HeartCommand command) throws CommandSyntaxException {
        Heart h = Heart.byId(StringArgumentType.getString(c, "heart"));
        if (h == null) return say(c, "Unknown heart.", 0);
        return command.run(c, h);
    }

    private static int say(CommandContext<CommandSourceStack> c, String text, int result) {
        c.getSource().sendSystemMessage(Style.msg(text));
        return result;
    }

    private static String owner(CommandContext<CommandSourceStack> c, Heart h) {
        var e = Registry.get(c.getSource().getServer()).entry(h);
        return e == null ? "available" : e.owner().isEmpty() ? "dropped, unclaimed" : e.ownerName();
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        for (Heart h : Heart.values()) {
            c.getSource().sendSystemMessage(Component.literal("\u2764 " + h.title()).withStyle(h.color(), ChatFormatting.BOLD)
                    .append(Component.literal((h.boss() ? " [boss]" : "") + "  " + owner(c, h)).withStyle(ChatFormatting.GRAY)));
        }
        return 1;
    }

    private void commands(RegisterCommandsEvent event) {
        java.util.function.Predicate<CommandSourceStack> admin = Commands.hasPermission(Commands.LEVEL_GAMEMASTERS);
        event.getDispatcher().register(Commands.literal("uh")
            .then(Commands.literal("hearts").executes(HeartSmp::list))
            .then(Commands.literal("registry").requires(admin).executes(HeartSmp::list))
            .then(Commands.literal("info").executes(HeartSmp::menu).then(heartArg().executes(c -> withHeart(c, (x, h) ->
                    say(x, h.title() + " | Passive: " + h.passive + " | 1: " + h.first + " | 2: " + h.second, 1)))))
            .then(Commands.literal("owner").then(heartArg().executes(c -> withHeart(c, (x, h) ->
                    say(x, h.title() + ": " + owner(x, h), 1)))))
            .then(Commands.literal("use").then(Commands.argument("slot", IntegerArgumentType.integer(1, 2))
                    .executes(c -> {
                        use(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "slot"));
                        return 1;
                    })))
            .then(Commands.literal("switch").executes(c -> {
                switchHeart(c.getSource().getPlayerOrException());
                return 1;
            }))
            .then(Commands.literal("drop").executes(c -> drop(c.getSource().getPlayerOrException(),
                            Registry.get(c.getSource().getServer()).active(c.getSource().getPlayerOrException()))
                    ? 1 : say(c, "You have no heart.", 0)))
            .then(Commands.literal("transfer").then(Commands.argument("player", EntityArgument.player())
                    .then(heartArg().executes(c -> withHeart(c, (x, h) -> {
                        ServerPlayer from = x.getSource().getPlayerOrException();
                        ServerPlayer to = EntityArgument.getPlayer(x, "player");
                        if (!owns(from, h)) return say(x, "You do not own that heart.", 0);
                        Registry.get(x.getSource().getServer()).assign(x.getSource().getServer(), h, to);
                        return say(x, "Transferred " + h.title() + ".", 1);
                    })))))
            .then(Commands.literal("give").requires(admin).then(Commands.argument("player", EntityArgument.player())
                    .then(heartArg().executes(c -> withHeart(c, (x, h) -> {
                        var server = x.getSource().getServer();
                        Registry registry = Registry.get(server);
                        if (registry.entry(h) != null) return say(x, "Already claimed or dropped. Revoke it first.", 0);
                        ServerPlayer target = EntityArgument.getPlayer(x, "player");
                        registry.assign(server, h, target);
                        return say(x, "Given.", 1);
                    })))))
            .then(Commands.literal("revoke").requires(admin).then(heartArg().executes(c -> withHeart(c, (x, h) -> {
                Registry.get(x.getSource().getServer()).revoke(x.getSource().getServer(), h);
                return say(x, h.title() + " is available again.", 1);
            })))));
    }
}
