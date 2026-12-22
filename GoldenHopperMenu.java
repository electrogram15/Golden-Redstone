package com.example.goldenredstone;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Uses the normal hopper screen, but the slots enforce the filter. */
public class GoldenHopperMenu extends AbstractContainerMenu {
    private final Container hopper;

    public GoldenHopperMenu(int containerId, Inventory inventory, Container hopper) {
        super(MenuType.HOPPER, containerId);
        this.hopper = hopper;
        for (int i = 0; i < 5; i++) {
            addSlot(new Slot(hopper, i, 44 + i * 18, 20) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return hopper.canPlaceItem(getContainerSlot(), stack);
                }
            });
        }
        addStandardInventorySlots(inventory, 8, 51);
    }

    @Override
    public boolean stillValid(Player player) {
        return hopper.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index < 5
                ? moveItemStackTo(stack, 5, slots.size(), true)
                : moveItemStackTo(stack, 0, 5, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }
}
