package net.sculknet.sculkprotect.mixin.tools;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.PortalShape;
import net.sculknet.sculkprotect.hook.BlockCapture;
import net.sculknet.sculkprotect.hook.HookContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(PortalShape.class)
abstract class PortalShapeMixin {
    @Shadow @Final private LevelAccessor level;

//? if <1.21 {
    @WrapMethod(method = "method_30488")
    private void sculkprotect$capturePortal(BlockState state, BlockPos pos, Operation<Void> original) {
        if (level instanceof Level world) {
            BlockCapture.observe(world, pos, new HookContext("portal", null), () -> original.call(state, pos));
        } else original.call(state, pos);
    }
//?} else {
/*
    @WrapMethod(method = "createPortalBlocks")
    private void sculkprotect$capturePortal(Operation<Void> original) {
        new HookContext("portal", null).capture(original::call);
    }
*/
//?}
}
