package net.sculknet.sculkprotect.mixin.blocks;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.level.Level;
import net.sculknet.sculkprotect.hook.BlockCapture;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(AnvilMenu.class)
abstract class AnvilMenuMixin {
//? if <1.21 {
    @WrapMethod(method = "method_24922")
    private static void sculkprotect$recordAnvilDamage(Player player, Level level, BlockPos pos, Operation<Void> original) {
        BlockCapture.observe(level, pos, "decay", player, () -> original.call(player, level, pos));
    }
//?} else {
/*
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "onTake",
            at = @org.spongepowered.asm.mixin.injection.At(value = "INVOKE",
                    target = "Lnet/minecraft/world/inventory/ContainerLevelAccess;execute(Ljava/util/function/BiConsumer;)V"))
    private void sculkprotect$recordAnvilDamage(net.minecraft.world.inventory.ContainerLevelAccess access,
            java.util.function.BiConsumer<Level, BlockPos> action, Operation<Void> original,
            Player player, net.minecraft.world.item.ItemStack stack) {
        original.call(access, (java.util.function.BiConsumer<Level, BlockPos>) (level, pos) ->
                BlockCapture.observe(level, pos, "decay", player, () -> { action.accept(level, pos); return null; }));
    }
*/
//?}
}
