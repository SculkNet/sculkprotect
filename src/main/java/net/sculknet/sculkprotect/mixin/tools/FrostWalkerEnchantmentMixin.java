package net.sculknet.sculkprotect.mixin.tools;

//? if <1.21 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.FrostWalkerEnchantment;
import net.minecraft.world.level.Level;
import net.sculknet.sculkprotect.hook.HookContext;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(FrostWalkerEnchantment.class)
abstract class FrostWalkerEnchantmentMixin {
    @WrapMethod(method = "onEntityMoved")
    private static void sculkprotect$captureFrost(LivingEntity entity, Level level, BlockPos pos, int levelValue,
                                           Operation<Void> original) {
        new HookContext("frost_walker", net.sculknet.sculkprotect.hook.Capture.profile(entity))
                .capture(() -> original.call(entity, level, pos, levelValue));
    }
}
//?} else {
/*
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.effects.ReplaceDisk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.HookContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ReplaceDisk.class)
abstract class FrostWalkerEnchantmentMixin {
    @WrapOperation(method = "apply", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean sculkprotect$captureFrost(ServerLevel level, BlockPos pos, BlockState state,
            Operation<Boolean> original, ServerLevel world, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 origin) {
        if (!state.is(Blocks.FROSTED_ICE)) return original.call(level, pos, state);
        return new HookContext("frost_walker", Capture.profile(entity)).capture(() -> original.call(level, pos, state));
    }
}
*/
//?}
