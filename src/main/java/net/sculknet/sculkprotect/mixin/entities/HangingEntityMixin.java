package net.sculknet.sculkprotect.mixin.entities;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if <1.21 {
@Mixin(HangingEntity.class)
public abstract class HangingEntityMixin {
    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/HangingEntity;discard()V"))
    private void sculkprotect$recordUnsupportedBreak(CallbackInfo callback) {
        HangingEntity self = (HangingEntity) (Object) this;
//?} else {
/*
@Mixin(net.minecraft.world.entity.decoration.BlockAttachedEntity.class)
public abstract class HangingEntityMixin {
    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/BlockAttachedEntity;discard()V"))
    private void sculkprotect$recordUnsupportedBreak(CallbackInfo callback) {
        net.minecraft.world.entity.decoration.BlockAttachedEntity self = (net.minecraft.world.entity.decoration.BlockAttachedEntity) (Object) this;
*/
//?}
        if (Capture.active() && self instanceof ItemFrame && self.level() instanceof ServerLevel world) {
            Capture.killed(world, self.blockPosition(), self, world.damageSources().magic());
        }
    }
}
