package net.sculknet.sculkprotect.mixin.entities;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.HookContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
abstract class ServerLevelSpawnMixin {
    @Inject(method = "addFreshEntity", at = @At("RETURN"))
    private void sculkprotect$captureSpawn(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && !(entity instanceof ServerPlayer) && !(entity instanceof ItemEntity)) {
            HookContext context = HookContext.current();
            Capture.entitySpawn((ServerLevel) (Object) this, entity,
                    context == null ? "unknown" : context.source(), context == null ? null : context.player());
        }
    }
}
