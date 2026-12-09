package net.sculknet.sculkprotect.hook;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class BlockCapture {
    private static final ThreadLocal<Set<ActiveKey>> ACTIVE = new ThreadLocal<>();

    private BlockCapture() {
    }

    public static <T> T observe(Level level, BlockPos position, String source, Entity actor, Supplier<T> operation) {
        return observe(level, position, new HookContext(source, Capture.profile(actor)), operation);
    }

    public static <T> T observe(Level level, BlockPos position, HookContext attribution, Supplier<T> operation) {
        if (!(level instanceof ServerLevel world) || !Capture.active()) {
            return operation.get();
        }
        BlockPos pos = position.immutable();
        ActiveKey key = new ActiveKey(world.dimension(), pos);
        Set<ActiveKey> active = ACTIVE.get();
        if (active != null && active.contains(key)) {
            return operation.get();
        }
        if (active == null) {
            active = new HashSet<>();
            ACTIVE.set(active);
        }
        active.add(key);
        try {
            BlockState before = world.getBlockState(pos);
            CompoundTag beforeData = Capture.snapshot(world.getBlockEntity(pos));
            T result = operation.get();
            BlockState after = world.getBlockState(pos);
            CompoundTag afterData = Capture.snapshot(world.getBlockEntity(pos));
            if (after != before || !java.util.Objects.equals(afterData, beforeData)) {
                boolean commandReplacement = attribution.source().equals("command") && !before.isAir() && !after.isAir();
                if (commandReplacement) {
                    Capture.block("block-break", world, pos, before, Blocks.AIR.defaultBlockState(),
                            beforeData, attribution.source(), attribution.player());
                    Capture.block("block-place", world, pos, Blocks.AIR.defaultBlockState(), after,
                            afterData, attribution.source(), attribution.player());
                } else {
                    String type = after.isAir() ? "block-break" : before.isAir() ? "block-place" : "block-change";
                    Capture.block(type, world, pos, before, after, before.isAir() ? afterData : beforeData,
                            attribution.source(), attribution.player());
                }
            }
            return result;
        } finally {
            active.remove(key);
            if (active.isEmpty()) {
                ACTIVE.remove();
            }
        }
    }

    private record ActiveKey(ResourceKey<Level> dimension, BlockPos position) {
    }
}
