package com.example.goldenredstone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class WallRedstoneBlock extends Block implements SimpleWaterloggedBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    public static final IntegerProperty POWER = BlockStateProperties.POWER;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static boolean measuring = false;

    public WallRedstoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.UP).setValue(POWER, 0).setValue(WATERLOGGED, false));
    }

    /** Using redstone dust on a wall, a ceiling or underwater places this block. */
    public static InteractionResult tryPlace(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(Items.REDSTONE) || player.isSpectator() || !player.mayBuild()) return InteractionResult.PASS;

        BlockPos clicked = hit.getBlockPos();
        BlockState clickedState = level.getBlockState(clicked);
        boolean usable = level.getBlockEntity(clicked) != null
                || clickedState.getBlock() instanceof LeverBlock || clickedState.getBlock() instanceof ButtonBlock;
        if (usable && !player.isSecondaryUseActive()) return InteractionResult.PASS;

        Direction face = hit.getDirection();
        BlockPos pos = clicked.relative(face);
        BlockState there = level.getBlockState(pos);
        if (!there.canBeReplaced()) return InteractionResult.PASS;

        FluidState fluid = level.getFluidState(pos);
        boolean water = fluid.getType() == Fluids.WATER;
        if (face == Direction.UP && fluid.isEmpty()) return InteractionResult.PASS; // normal dust

        BlockState state = GoldenRedstone.WALL_REDSTONE.defaultBlockState()
                .setValue(FACING, face).setValue(WATERLOGGED, water);
        if (!state.canSurvive(level, pos)) return InteractionResult.PASS;

        if (!level.isClientSide()) {
            level.setBlock(pos, state, 3);
            level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
            if (!player.isCreative()) stack.shrink(1);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWER, WATERLOGGED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case UP -> Block.box(0, 0, 0, 16, 2, 16);
            case DOWN -> Block.box(0, 14, 0, 16, 16, 16);
            case NORTH -> Block.box(0, 0, 14, 16, 16, 16);
            case SOUTH -> Block.box(0, 0, 0, 16, 16, 2);
            case WEST -> Block.box(14, 0, 0, 16, 16, 16);
            case EAST -> Block.box(0, 0, 0, 2, 16, 16);
        };
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos support = pos.relative(facing.getOpposite());
        return level.getBlockState(support).isFaceSturdy(level, support, facing);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (state.getValue(WATERLOGGED)) ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return state.canSurvive(level, pos) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    private int incomingPower(Level level, BlockPos pos) {
        int best = 0;
        measuring = true;
        try {
            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                BlockState other = level.getBlockState(next);
                if (other.is(this)) {
                    best = Math.max(best, other.getValue(POWER) - 1);
                } else if (other.getBlock() instanceof RedStoneWireBlock) {
                    best = Math.max(best, other.getValue(RedStoneWireBlock.POWER) - 1);
                } else {
                    best = Math.max(best, level.getSignal(next, dir));
                }
            }
        } finally {
            measuring = false;
        }
        return Math.min(best, 15);
    }

    private void refresh(BlockState state, Level level, BlockPos pos) {
        if (level.isClientSide()) return;
        int power = incomingPower(level, pos);
        if (power != state.getValue(POWER)) {
            level.setBlock(pos, state.setValue(POWER, power), 2);
            notifyAround(state, level, pos);
        }
    }

    private void notifyAround(BlockState state, Level level, BlockPos pos) {
        level.updateNeighborsAt(pos, this);
        level.updateNeighborsAt(pos.relative(state.getValue(FACING).getOpposite()), this);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
            Orientation orientation, boolean movedByPiston) {
        BlockState current = level.getBlockState(pos);
        if (current.is(this)) refresh(current, level, pos);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!oldState.is(this)) {
            refresh(state, level, pos);
            notifyAround(state, level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level,
            BlockPos pos, boolean movedByPiston) {
        notifyAround(state, level, pos);
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return !measuring;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return measuring ? 0 : state.getValue(POWER);
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return !measuring && direction == state.getValue(FACING) ? state.getValue(POWER) : 0;
    }
}
