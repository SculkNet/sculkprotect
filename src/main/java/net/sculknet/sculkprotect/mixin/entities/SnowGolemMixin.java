package net.sculknet.sculkprotect.mixin.entities;

//? if fabric {
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.player.Player;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SnowGolem.class)
public abstract class SnowGolemMixin {
    @Unique private CompoundTag sculkprotect$beforeShear;

    @Inject(method = "mobInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/SnowGolem;shear(Lnet/minecraft/sounds/SoundSource;)V"))
    private void sculkprotect$captureShear(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> callback) {
        SnowGolem self = (SnowGolem) (Object) this;
        sculkprotect$beforeShear = Capture.active() && self.level() instanceof ServerLevel ? Capture.snapshot(self) : null;
    }

    @Inject(method = "mobInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/SnowGolem;shear(Lnet/minecraft/sounds/SoundSource;)V", shift = At.Shift.AFTER))
    private void sculkprotect$recordShear(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> callback) {
        SnowGolem self = (SnowGolem) (Object) this;
        if (sculkprotect$beforeShear != null && self.level() instanceof ServerLevel world) {
            Capture.entityChange(world, self.blockPosition(), sculkprotect$beforeShear, self, null, player, "shear");
        }
        sculkprotect$beforeShear = null;
    }
}
//?}
