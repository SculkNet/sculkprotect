package net.sculknet.sculkprotect.mixin.blocks.terrain;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.sculknet.sculkprotect.hook.Capture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(IceBlock.class)
abstract class IceBlockMixin {
    @WrapMethod(method = "melt")
    protected void sculkprotect$captureMelt(BlockState state, Level level, BlockPos pos, Operation<Void> original) {
        if (!(level instanceof ServerLevel world) || !Capture.active()) {
            original.call(state, level, pos);
            return;
        }
        var snapshot = Capture.snapshot(world.getBlockEntity(pos));
        original.call(state, level, pos);
        BlockState melted = world.getBlockState(pos);
        if (melted != state) {
            BlockState air = Blocks.AIR.defaultBlockState();
            Capture.block("block-break", world, pos, state, air, snapshot, "melt", null);
            if (!melted.isAir()) {
                Capture.block("block-place", world, pos, air, melted, snapshot, "melt", null);
            }
        }
    }
}
