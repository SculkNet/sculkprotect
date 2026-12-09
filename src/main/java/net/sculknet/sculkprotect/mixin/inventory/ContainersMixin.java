package net.sculknet.sculkprotect.mixin.inventory;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.sculknet.sculkprotect.api.ActionEvents;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.InventoryPosition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Containers.class)
abstract class ContainersMixin {
    @Inject(method = "dropContents", at = @At("HEAD"))
    private static void sculkprotect$recordContentsBroken(Level level, BlockPos pos, Container container, CallbackInfo ci) {
        if (!(level instanceof ServerLevel world) || !(container instanceof InventoryPosition located) || !Capture.active()) return;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty()) ActionEvents.ITEM_REMOVE.invoker().record(world, located.sculkprotect$position(), stack.copy(), "broke", null);
        }
    }
}
