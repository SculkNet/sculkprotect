package net.sculknet.sculkprotect.mixin.tools;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.HoneycombItem;
import net.sculknet.sculkprotect.hook.HookContext;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(HoneycombItem.class)
abstract class HoneycombItemMixin {
    @WrapMethod(method = "useOn")
    private InteractionResult sculkprotect$captureUse(UseOnContext context, Operation<InteractionResult> original) {
        Player player = context.getPlayer();
        HookContext attribution = new HookContext(player == null ? "interact" : "player",
                net.sculknet.sculkprotect.hook.Capture.profile(player));
        return attribution.capture(() -> original.call(context));
    }
}
