package net.sculknet.sculkprotect.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public interface ActionType {
    String identifier();

    default ActionRecord createRecord() {
        return ActionRecord.builder(identifier()).build();
    }

    default boolean rollback(ActionRecord action, MinecraftServer server) {
        return false;
    }

    default boolean restore(ActionRecord action, MinecraftServer server) {
        return false;
    }

    default void preview(ActionRecord action, ServerPlayer player, boolean restore, PreviewSink sink) {
    }

    interface PreviewSink {
        void block(ServerLevel world, BlockPos position, BlockState state);

        void item(ServerLevel world, BlockPos position, ItemStack stack, boolean add);

        void entity(Entity entity, boolean show);
    }
}
