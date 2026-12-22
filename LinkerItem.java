package com.example.goldenredstone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;

public class LinkerItem extends Item {
    public LinkerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isSecondaryUseActive()) return InteractionResult.PASS;
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LeverBlock) && !(state.getBlock() instanceof ButtonBlock)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            context.getItemInHand().set(GoldenRedstone.LINK, GlobalPos.of(level.dimension(), pos.immutable()));
            player.sendOverlayMessage(Component.literal("Linked to " + pos.toShortString()));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        GlobalPos link = player.getItemInHand(hand).get(GoldenRedstone.LINK);
        if (level.isClientSide()) return InteractionResult.SUCCESS;

        if (link == null) {
            player.sendOverlayMessage(Component.literal("Sneak + right-click a lever or button to link"));
        } else if (!link.dimension().equals(level.dimension())) {
            player.sendOverlayMessage(Component.literal("Linked block is in another dimension"));
        } else if (!level.isLoaded(link.pos())) {
            player.sendOverlayMessage(Component.literal("Linked block is too far away (not loaded)"));
        } else {
            BlockPos pos = link.pos();
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof LeverBlock lever) {
                lever.pull(state, level, pos, player);
            } else if (state.getBlock() instanceof ButtonBlock button) {
                if (!state.getValue(ButtonBlock.POWERED)) button.press(state, level, pos, player);
            } else {
                player.sendOverlayMessage(Component.literal("The linked lever or button is gone"));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
