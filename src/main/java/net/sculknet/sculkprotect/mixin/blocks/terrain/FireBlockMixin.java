package net.sculknet.sculkprotect.mixin.blocks.terrain;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.sculknet.sculkprotect.hook.Capture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Mixin(FireBlock.class)
abstract class FireBlockMixin {
//? if fabric {
    @WrapMethod(method = "checkBurnOut")
    private void sculkprotect$captureBurn(Level level, BlockPos pos, int age, RandomSource random, int chance, Operation<Void> original) {
        if (!(level instanceof ServerLevel world) || !Capture.active()) {
            original.call(level, pos, age, random, chance);
            return;
        }
        var before = world.getBlockState(pos);
        var snapshot = Capture.snapshot(world.getBlockEntity(pos));
        original.call(level, pos, age, random, chance);
        if (!before.isAir() && !before.is(BlockTags.FIRE) && before != world.getBlockState(pos)) {
            Capture.block("block-break", world, pos, before, Blocks.AIR.defaultBlockState(), snapshot, "fire", null);
        }
    }
//?} else {
/*
    @WrapMethod(method = "checkBurnOut")
    private void sculkprotect$captureBurn(Level level, BlockPos pos, int age, RandomSource random, int chance, net.minecraft.core.Direction face, Operation<Void> original) {
        if (!(level instanceof ServerLevel world) || !Capture.active()) {
            original.call(level, pos, age, random, chance, face);
            return;
        }
        var before = world.getBlockState(pos);
        var snapshot = Capture.snapshot(world.getBlockEntity(pos));
        original.call(level, pos, age, random, chance, face);
        if (!before.isAir() && !before.is(BlockTags.FIRE) && before != world.getBlockState(pos)) {
            Capture.block("block-break", world, pos, before, Blocks.AIR.defaultBlockState(), snapshot, "fire", null);
        }
    }
*/
//?}
}
