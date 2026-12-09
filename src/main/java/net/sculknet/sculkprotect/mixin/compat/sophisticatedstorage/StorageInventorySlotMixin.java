package net.sculknet.sculkprotect.mixin.compat.sophisticatedstorage;

//? if fabric && =1.20.1 {
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageInventorySlot;
import net.sculknet.sculkprotect.hook.TrackedSlot;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = StorageInventorySlot.class, remap = false)
abstract class StorageInventorySlotMixin implements TrackedSlot {
}
//?}
