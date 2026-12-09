package net.sculknet.sculkprotect.mixin.preview;

import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.sculknet.sculkprotect.preview.PreviewService;
import net.sculknet.sculkprotect.hook.InventoryMenuState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = "net.minecraft.server.level.ServerPlayer$1")
abstract class ServerPlayerMenuSyncMixin {
//? if fabric {
    @Shadow @Final private ServerPlayer field_29182;
//?} else {
/*
    @Shadow(aliases = "this$0") @Final private ServerPlayer field_29182;
*/
//?}

    @ModifyArg(method = "sendInitialData", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/game/ClientboundContainerSetContentPacket;<init>(IILnet/minecraft/core/NonNullList;Lnet/minecraft/world/item/ItemStack;)V"), index = 2)
    private NonNullList<ItemStack> sculkprotect$previewInitialContents(NonNullList<ItemStack> contents,
            @Local(argsOnly = true) AbstractContainerMenu menu) {
        var position = menu instanceof InventoryMenuState state ? state.sculkprotect$position() : null;
        PreviewService service = PreviewService.active();
        if (position == null || service == null) return contents;
        List<ItemStack> changed = service.previewContents(field_29182, position, contents);
        NonNullList<ItemStack> result = NonNullList.withSize(changed.size(), ItemStack.EMPTY);
        for (int i = 0; i < changed.size(); i++) result.set(i, changed.get(i));
        return result;
    }
}
