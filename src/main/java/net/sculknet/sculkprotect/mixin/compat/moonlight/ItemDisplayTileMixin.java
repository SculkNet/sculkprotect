package net.sculknet.sculkprotect.mixin.compat.moonlight;

import net.mehvahdjukaar.moonlight.api.block.ItemDisplayTile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ItemDisplayTile.class, remap = false)
public abstract class ItemDisplayTileMixin {
    @Inject(method = "onItemAdded", at = @At("HEAD"))
    private void sculkprotect$recordItemAdded(Player player, ItemStack stack, int slot, CallbackInfo ci) {
        ItemDisplayTile self = (ItemDisplayTile) (Object) this;
        if (self.getLevel() instanceof ServerLevel world && !stack.isEmpty() && Capture.active()) {
            Capture.inventory("item-insert", world, self.getBlockPos(), stack.copy(), "player", player);
        }
    }

    @Inject(method = "onItemRemoved", at = @At("HEAD"))
    private void sculkprotect$recordItemRemoved(Player player, ItemStack stack, int slot, CallbackInfo ci) {
        ItemDisplayTile self = (ItemDisplayTile) (Object) this;
        if (self.getLevel() instanceof ServerLevel world && !stack.isEmpty() && Capture.active()) {
            Capture.inventory("item-remove", world, self.getBlockPos(), stack.copy(), "player", player);
        }
    }
}
