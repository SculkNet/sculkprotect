package net.sculknet.sculkprotect.util;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;

public final class ContainerHelper {
    private ContainerHelper() { }

    public static Container find(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof WorldlyContainerHolder holder) {
            return holder.getContainer(state, level, pos);
        }
        if (state.hasBlockEntity()) {
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity instanceof Container container) {
                if (entity instanceof ChestBlockEntity && state.getBlock() instanceof ChestBlock chestBlock) {
                    return ChestBlock.getContainer(chestBlock, state, level, pos, true);
                }
                return container;
            }
        }
        return null;
    }

    public static boolean add(ItemStack requested, Container container) {
        if (requested.isEmpty()) return true;
        int capacity = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack slot = container.getItem(i);
            if (slot.isEmpty()) capacity += requested.getMaxStackSize();
            else if (ItemStack.isSameItemSameTags(slot, requested)) capacity += Math.max(0, slot.getMaxStackSize() - slot.getCount());
        }
        if (capacity < requested.getCount()) return false;
        int remaining = requested.getCount();
        for (int i = 0; i < container.getContainerSize() && remaining > 0; i++) {
            ItemStack slot = container.getItem(i);
            if (slot.isEmpty()) {
                int count = Math.min(remaining, requested.getMaxStackSize());
                ItemStack placed = requested.copy();
                placed.setCount(count);
                container.setItem(i, placed);
                remaining -= count;
            } else if (ItemStack.isSameItemSameTags(slot, requested)) {
                int count = Math.min(remaining, Math.max(0, slot.getMaxStackSize() - slot.getCount()));
                slot.grow(count);
                remaining -= count;
            }
        }
        container.setChanged();
        return true;
    }

    public static boolean remove(ItemStack requested, Container container) {
        if (requested.isEmpty()) return true;
        int total = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack slot = container.getItem(i);
            if (ItemStack.isSameItemSameTags(slot, requested)) total += slot.getCount();
        }
        if (total < requested.getCount()) return false;
        int remaining = requested.getCount();
        for (int i = 0; i < container.getContainerSize() && remaining > 0; i++) {
            ItemStack slot = container.getItem(i);
            if (!ItemStack.isSameItemSameTags(slot, requested)) continue;
            int count = Math.min(remaining, slot.getCount());
            slot.shrink(count);
            remaining -= count;
            if (slot.isEmpty()) container.setItem(i, ItemStack.EMPTY);
        }
        container.setChanged();
        return true;
    }

    public static boolean addStorage(ServerLevel level, BlockPos pos, ItemStack requested) {
        if (requested.isEmpty()) {
            return true;
        }
        Storage<ItemVariant> storage = ItemStorage.SIDED.find(level, pos, null);
        if (storage == null) {
            return false;
        }
        try (Transaction tx = Transaction.openOuter()) {
            long inserted = storage.insert(ItemVariant.of(requested), requested.getCount(), tx);
            if (inserted == requested.getCount()) {
                tx.commit();
                return true;
            }
        }
        return false;
    }

    public static boolean removeStorage(ServerLevel level, BlockPos pos, ItemStack requested) {
        if (requested.isEmpty()) {
            return true;
        }
        Storage<ItemVariant> storage = ItemStorage.SIDED.find(level, pos, null);
        if (storage == null) {
            return false;
        }
        try (Transaction tx = Transaction.openOuter()) {
            long extracted = storage.extract(ItemVariant.of(requested), requested.getCount(), tx);
            if (extracted == requested.getCount()) {
                tx.commit();
                return true;
            }
        }
        return false;
    }

    public static boolean removeBook(BlockEntity entity) {
        if (!(entity instanceof LecternBlockEntity lectern) || lectern.getLevel() == null) return false;
        lectern.setBook(ItemStack.EMPTY);
        LecternBlock.resetBookState(null, lectern.getLevel(), lectern.getBlockPos(), lectern.getBlockState(), false);
        return true;
    }

    public static boolean addBook(BlockEntity entity, ItemStack book) {
        if (!(entity instanceof LecternBlockEntity lectern) || lectern.getLevel() == null || !lectern.getBook().isEmpty()) return false;
        lectern.setBook(book.copy());
        LecternBlock.resetBookState(null, lectern.getLevel(), lectern.getBlockPos(), lectern.getBlockState(), true);
        return true;
    }
}
