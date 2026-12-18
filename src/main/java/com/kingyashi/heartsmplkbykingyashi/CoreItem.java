package com.kingyashi.heartsmplkbykingyashi;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** Right-click to wake the boss this core belongs to. Uses up one core. */
public class CoreItem extends Item {
    private final Bosses.Type type;

    public CoreItem(Bosses.Type type, Properties properties) {
        super(properties);
        this.type = type;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        String problem = Bosses.summonWithCore(p, type);
        if (problem != null) {
            p.displayClientMessage(Style.msg(problem, ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        p.getItemInHand(hand).shrink(1);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> out, TooltipFlag flag) {
        out.accept(Style.line("\u2620 Summons the " + type.title, type.chat));
        out.accept(Style.line("Works in the " + type.dimensionName, ChatFormatting.GRAY));
        out.accept(Style.line("\u27A4 Right-click to use (one core is consumed)", ChatFormatting.DARK_GRAY));
    }
}
