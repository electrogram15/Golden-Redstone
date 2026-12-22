package com.example.goldenredstone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

public class GoldenHopperBlockEntity extends BaseContainerBlockEntity {
    private NonNullList<ItemStack> items = NonNullList.withSize(5, ItemStack.EMPTY);

    public GoldenHopperBlockEntity(BlockPos pos, BlockState state) {
        super(GoldenRedstone.GOLDEN_HOPPER_ENTITY, pos, state);
    }

    /** The first item put in is the filter. Empty the hopper to choose a new one. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        for (ItemStack held : items) {
            if (!held.isEmpty() && !ItemStack.isSameItem(held, stack)) return false;
        }
        return true;
    }

    /** Stops a hopper underneath from stealing the filter item. */
    @Override
    public boolean canTakeItem(Container into, int slot, ItemStack stack) {
        return items.stream().mapToInt(ItemStack::getCount).sum() > 1;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, GoldenHopperBlockEntity hopper) {
        if (level.hasNeighborSignal(pos)) return; // redstone locks it, like a normal hopper
        hopper.push(level, pos, state.getValue(GoldenHopperBlock.FACING));
        hopper.pull(level, pos.above());
    }

    /** Moves everything out at once, always keeping one item behind as the filter. */
    private void push(Level level, BlockPos pos, Direction facing) {
        Container target = HopperBlockEntity.getContainerAt(level, pos.relative(facing));
        if (target == null) return;
        boolean keptOne = false;
        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            if (stack.isEmpty()) continue;
            int spare = keptOne ? stack.getCount() : stack.getCount() - 1;
            keptOne = true;
            if (spare <= 0) continue;
            ItemStack rest = HopperBlockEntity.addItem(this, target, stack.copyWithCount(spare), facing.getOpposite());
            int moved = spare - rest.getCount();
            if (moved > 0) {
                stack.shrink(moved);
                setChanged();
                target.setChanged();
            }
        }
    }

    private void pull(Level level, BlockPos above) {
        Container source = HopperBlockEntity.getContainerAt(level, above);
        if (source != null) {
            for (int i = 0; i < source.getContainerSize(); i++) {
                ItemStack stack = source.getItem(i);
                if (stack.isEmpty() || !canPlaceItem(0, stack)) continue;
                if (!source.canTakeItem(this, i, stack)) continue;
                if (source instanceof WorldlyContainer sided && !sided.canTakeItemThroughFace(i, stack, Direction.DOWN)) continue;
                ItemStack rest = HopperBlockEntity.addItem(source, this, stack.copy(), null);
                if (rest.getCount() != stack.getCount()) {
                    source.setItem(i, rest);
                    source.setChanged();
                }
            }
            return;
        }
        AABB mouth = new AABB(above).expandTowards(0, -0.4, 0);
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, mouth, e -> e.isAlive())) {
            ItemStack stack = entity.getItem();
            if (!canPlaceItem(0, stack)) continue;
            ItemStack rest = HopperBlockEntity.addItem(null, this, stack.copy(), null);
            if (rest.isEmpty()) entity.discard();
            else entity.setItem(rest);
        }
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> newItems) {
        items = newItems;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.goldenredstone.golden_hopper");
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new GoldenHopperMenu(containerId, inventory, this);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items = NonNullList.withSize(5, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items);
    }
}
