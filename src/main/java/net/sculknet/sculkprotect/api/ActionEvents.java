package net.sculknet.sculkprotect.api;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class ActionEvents {
    public static final Event<BlockAction> BLOCK_PLACE = blockEvent();
    public static final Event<BlockAction> BLOCK_BREAK = blockEvent();
    public static final Event<BlockChange> BLOCK_CHANGE = EventFactory.createArrayBacked(BlockChange.class,
            listeners -> (world, pos, before, after, priorEntity, currentEntity, source, player) -> {
                for (BlockChange listener : listeners) {
                    listener.record(world, pos, before, after, priorEntity, currentEntity, source, player);
                }
            });
    public static final Event<InventoryAction> ITEM_INSERT = inventoryEvent();
    public static final Event<InventoryAction> ITEM_REMOVE = inventoryEvent();
    public static final Event<EntityKill> ENTITY_KILL = EventFactory.createArrayBacked(EntityKill.class,
            listeners -> (world, pos, entity, damage) -> {
                for (EntityKill listener : listeners) {
                    listener.record(world, pos, entity, damage);
                }
            });
    public static final Event<EntityChange> ENTITY_CHANGE = EventFactory.createArrayBacked(EntityChange.class,
            listeners -> (world, pos, before, entity, stack, actor, source) -> {
                for (EntityChange listener : listeners) {
                    listener.record(world, pos, before, entity, stack, actor, source);
                }
            });

    private ActionEvents() {
    }

    private static Event<BlockAction> blockEvent() {
        return EventFactory.createArrayBacked(BlockAction.class, listeners -> (world, pos, state, entity, source, player) -> {
            for (BlockAction listener : listeners) {
                listener.record(world, pos, state, entity, source, player);
            }
        });
    }

    private static Event<InventoryAction> inventoryEvent() {
        return EventFactory.createArrayBacked(InventoryAction.class, listeners -> (world, pos, stack, source, actor) -> {
            for (InventoryAction listener : listeners) {
                listener.record(world, pos, stack, source, actor);
            }
        });
    }

    @FunctionalInterface
    public interface BlockAction {
        void record(ServerLevel world, BlockPos pos, BlockState state, BlockEntity entity, String source, ServerPlayer player);

        default void record(ServerLevel world, BlockPos pos, BlockState state, BlockEntity entity, ServerPlayer player) {
            record(world, pos, state, entity, "player", player);
        }

        default void record(ServerLevel world, BlockPos pos, BlockState state, BlockEntity entity, String source) {
            record(world, pos, state, entity, source, null);
        }
    }

    @FunctionalInterface
    public interface BlockChange {
        void record(ServerLevel world, BlockPos pos, BlockState before, BlockState after, BlockEntity priorEntity,
                    BlockEntity currentEntity, String source, ServerPlayer player);
    }

    @FunctionalInterface
    public interface InventoryAction {
        void record(ServerLevel world, BlockPos pos, ItemStack stack, String source, LivingEntity actor);
    }

    @FunctionalInterface
    public interface EntityKill {
        void record(ServerLevel world, BlockPos pos, Entity entity, DamageSource damage);
    }

    @FunctionalInterface
    public interface EntityChange {
        void record(ServerLevel world, BlockPos pos, CompoundTag before, Entity entity, ItemStack stack, Entity actor, String source);
    }
}
