package net.sculknet.sculkprotect.hook;

//? if <1.21 {
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;

public record InventoryKey(Item item, CompoundTag tag) {
}
//?} else {
/*
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public record InventoryKey(Item item, DataComponentPatch patch) {
    public ItemStack stack(int count) {
        ItemStack stack = new ItemStack(item, count);
        stack.applyComponents(patch);
        return stack;
    }
}
*/
//?}
