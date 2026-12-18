package com.kingyashi.heartsmplkbykingyashi;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

public class HeartItem extends Item {
    private final Heart heart;

    public HeartItem(Heart heart, Properties properties) {
        super(properties);
        this.heart = heart;
    }

    public ItemStack stack(String serial) {
        ItemStack stack = new ItemStack(this);
        CompoundTag tag = new CompoundTag();
        tag.putString("serial", serial);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        ItemStack stack = p.getItemInHand(hand);
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        String serial = data == null ? "" : data.copyTag().getStringOr("serial", "");
        var server = p.level().getServer();
        Registry registry = Registry.get(server);
        Registry.Entry e = registry.entry(heart);
        stack.shrink(1);
        if (e == null || !e.owner().isEmpty() || !e.serial().equals(serial)) {
            p.sendSystemMessage(Style.msg("That heart was a powerless copy.", ChatFormatting.RED));
        } else {
            registry.assign(server, heart, p);
            server.getPlayerList().broadcastSystemMessage(Style.prefix().append(Component.literal(
                    p.getGameProfile().name() + " claimed the " + heart.title() + "!").withStyle(heart.color(), ChatFormatting.BOLD)), false);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> out, TooltipFlag flag) {
        if (stack.has(DataComponents.LORE)) return;
        out.accept(Style.line("\u2726 Passive: " + heart.passive, ChatFormatting.GRAY));
        out.accept(Style.line("[F] " + heart.first, ChatFormatting.AQUA));
        out.accept(Style.line("[G] " + heart.second, ChatFormatting.AQUA));
        out.accept(Style.line("\u2764 +5 max health", ChatFormatting.RED));
        out.accept(Style.line("\u27A4 Right-click to bind", ChatFormatting.DARK_GRAY));
    }
}
