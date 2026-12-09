package net.sculknet.sculkprotect.mixin.tools;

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
                .capture(() -> { original.call(entity, level, pos, levelValue); return null; });
    }
}
