package net.sculknet.sculkprotect.mixin.entities;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Cat.class)
public abstract class CatMixin {
    @Unique private CompoundTag sculkprotect$beforeDye;

    @Inject(method = "mobInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/Cat;setCollarColor(Lnet/minecraft/world/item/DyeColor;)V"))
    private void sculkprotect$captureDye(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> callback) {
        Cat self = (Cat) (Object) this;
        sculkprotect$beforeDye = Capture.active() && self.level() instanceof ServerLevel ? Capture.snapshot(self) : null;
    }

    @Inject(method = "mobInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/Cat;setCollarColor(Lnet/minecraft/world/item/DyeColor;)V", shift = At.Shift.AFTER))
    private void sculkprotect$recordDye(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> callback) {
        Cat self = (Cat) (Object) this;
        if (sculkprotect$beforeDye != null && self.level() instanceof ServerLevel world) {
            Capture.entityChange(world, self.blockPosition(), sculkprotect$beforeDye, self,
                    player.getItemInHand(hand).copy(), player, "dye");
        }
        sculkprotect$beforeDye = null;
    }
}
