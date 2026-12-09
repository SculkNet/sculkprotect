package net.sculknet.sculkprotect.mixin.entities;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "drop", at = @At("RETURN"))
    private void sculkprotect$recordDrop(ItemStack stack, boolean randomThrowing, boolean retainOwnership,
                                  CallbackInfoReturnable<ItemEntity> callback) {
        ItemEntity dropped = callback.getReturnValue();
        if (Capture.active() && dropped != null) {
            Capture.itemEntity("item-drop", dropped, dropped.getItem(), Capture.snapshot(dropped), (ServerPlayer) (Object) this);
        }
    }

    @Inject(method = "startRiding", at = @At("RETURN"))
    private void sculkprotect$recordMount(Entity vehicle, boolean force, CallbackInfoReturnable<Boolean> callback) {
        if (Capture.active() && callback.getReturnValue()) {
            Capture.ride("entity-mount", vehicle, (ServerPlayer) (Object) this);
        }
    }
}
