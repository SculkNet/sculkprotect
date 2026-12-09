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
    @WrapMethod(method = "method_24922")
    private static void sculkprotect$recordAnvilDamage(Player player, Level level, BlockPos pos, Operation<Void> original) {
        BlockCapture.observe(level, pos, "decay", player, () -> original.call(player, level, pos));
    }
}
