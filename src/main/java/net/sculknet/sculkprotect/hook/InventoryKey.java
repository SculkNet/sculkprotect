package net.sculknet.sculkprotect.hook;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;

public record InventoryKey(Item item, CompoundTag tag) {
}
