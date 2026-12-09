package net.sculknet.sculkprotect.mixin.entities;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
    @Unique private ItemStack sculkprotect$beforePickup = ItemStack.EMPTY;

    @Inject(method = "playerTouch", at = @At("HEAD"))
    private void sculkprotect$capturePickup(Player player, CallbackInfo callback) {
        ItemEntity self = (ItemEntity) (Object) this;
        sculkprotect$beforePickup = Capture.active() && player instanceof net.minecraft.server.level.ServerPlayer
                ? self.getItem().copy() : ItemStack.EMPTY;
    }

    @Inject(method = "playerTouch", at = @At("RETURN"))
    private void sculkprotect$recordPickup(Player player, CallbackInfo callback) {
        ItemEntity self = (ItemEntity) (Object) this;
        if (Capture.active() && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                && !sculkprotect$beforePickup.isEmpty()) {
            int pickedCount = sculkprotect$beforePickup.getCount() - self.getItem().getCount();
            if (pickedCount > 0 && self.level() instanceof ServerLevel world) {
                ItemStack picked = sculkprotect$beforePickup.copy();
                picked.setCount(pickedCount);
                ItemEntity snapshot = new ItemEntity(world, self.getX(), self.getY(), self.getZ(), picked);
                Capture.itemEntity("item-pick-up", snapshot, picked, Capture.snapshot(snapshot), serverPlayer);
            }
        }
        sculkprotect$beforePickup = ItemStack.EMPTY;
    }
}
