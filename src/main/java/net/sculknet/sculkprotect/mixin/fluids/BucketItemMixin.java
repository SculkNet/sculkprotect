package net.sculknet.sculkprotect.mixin.fluids;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.server.level.ServerLevel;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.HookContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(BucketItem.class)
abstract class BucketItemMixin {
    @Shadow @Final private Fluid content;

//? if fabric {
    @WrapMethod(method = "emptyContents")
    private boolean sculkprotect$captureEmpty(Player player, Level level, BlockPos pos, BlockHitResult hit,
                                       Operation<Boolean> original) {
        if (!(level instanceof ServerLevel world) || !Capture.active()) {
            return original.call(player, level, pos, hit);
        }
        BlockPos target = pos.immutable();
        BlockState before = world.getBlockState(target);
        var beforeData = Capture.snapshot(world.getBlockEntity(target));
        boolean placed = HookContext.withoutCapture(() -> original.call(player, level, target, hit));
        if (!placed) return false;

        var profile = Capture.profile(player);
        String source = player == null ? "redstone" : "player";
        BlockState after = world.getBlockState(target);
        BlockState fluidState = content.defaultFluidState().createLegacyBlock();
        boolean waterlogged = after.hasProperty(BlockStateProperties.WATERLOGGED)
                && after.getValue(BlockStateProperties.WATERLOGGED);
        if (waterlogged) {
            Capture.block("block-place", world, target, Blocks.AIR.defaultBlockState(), fluidState,
                    null, source, profile);
            Capture.block("block-change", world, target, before, after,
                    Capture.snapshot(world.getBlockEntity(target)), source, profile);
        } else {
            if (!before.isAir()) {
                Capture.block("block-break", world, target, before, Blocks.AIR.defaultBlockState(),
                        beforeData, "fluid", profile);
            }
            Capture.block("block-place", world, target, Blocks.AIR.defaultBlockState(), fluidState,
                    null, source, profile);
        }
        return true;
    }
//?} else {
/*
    @WrapMethod(method = "emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z")
    private boolean sculkprotect$captureEmpty(Player player, Level level, BlockPos pos, BlockHitResult hit, ItemStack container,
                                       Operation<Boolean> original) {
        if (!(level instanceof ServerLevel world) || !Capture.active()) {
            return original.call(player, level, pos, hit, container);
        }
        BlockPos target = pos.immutable();
        BlockState before = world.getBlockState(target);
        var beforeData = Capture.snapshot(world.getBlockEntity(target));
        boolean placed = HookContext.withoutCapture(() -> original.call(player, level, target, hit, container));
        if (!placed) return false;

        var profile = Capture.profile(player);
        String source = player == null ? "redstone" : "player";
        BlockState after = world.getBlockState(target);
        BlockState fluidState = content.defaultFluidState().createLegacyBlock();
        boolean waterlogged = after.hasProperty(BlockStateProperties.WATERLOGGED)
                && after.getValue(BlockStateProperties.WATERLOGGED);
        if (waterlogged) {
            Capture.block("block-place", world, target, Blocks.AIR.defaultBlockState(), fluidState,
                    null, source, profile);
            Capture.block("block-change", world, target, before, after,
                    Capture.snapshot(world.getBlockEntity(target)), source, profile);
        } else {
            if (!before.isAir()) {
                Capture.block("block-break", world, target, before, Blocks.AIR.defaultBlockState(),
                        beforeData, "fluid", profile);
            }
            Capture.block("block-place", world, target, Blocks.AIR.defaultBlockState(), fluidState,
                    null, source, profile);
        }
        return true;
    }
*/
//?}

    @WrapMethod(method = "use")
    private InteractionResultHolder<ItemStack> sculkprotect$capturePickup(Level level, Player player, InteractionHand hand,
                                                                    Operation<InteractionResultHolder<ItemStack>> original) {
        return new HookContext("player", Capture.profile(player))
                .capture(() -> original.call(level, player, hand));
    }
}
