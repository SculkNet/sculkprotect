package net.sculknet.sculkprotect.mixin.entities;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ArmorStand.class)
public abstract class ArmorStandMixin {
    @Unique private CompoundTag sculkprotect$beforeSwap;
    @Unique private ItemStack sculkprotect$oldEquipment = ItemStack.EMPTY;

    @Inject(method = "swapItem", at = @At("HEAD"))
    private void sculkprotect$captureSwap(Player player, EquipmentSlot slot, ItemStack stack,
                                   net.minecraft.world.InteractionHand hand,
                                   CallbackInfoReturnable<Boolean> callback) {
        ArmorStand self = (ArmorStand) (Object) this;
        sculkprotect$beforeSwap = Capture.active() && player.level() instanceof ServerLevel ? Capture.snapshot(self) : null;
        sculkprotect$oldEquipment = sculkprotect$beforeSwap != null ? self.getItemBySlot(slot).copy() : ItemStack.EMPTY;
    }

    @Inject(method = "swapItem", at = @At("RETURN"))
    private void sculkprotect$recordSwap(Player player, EquipmentSlot slot, ItemStack stack,
                                  net.minecraft.world.InteractionHand hand,
                                  CallbackInfoReturnable<Boolean> callback) {
        ArmorStand self = (ArmorStand) (Object) this;
        if (sculkprotect$beforeSwap != null && callback.getReturnValue() && player.level() instanceof ServerLevel world) {
            if (!sculkprotect$oldEquipment.isEmpty()) Capture.entityChange(world, self.blockPosition(),
                    sculkprotect$beforeSwap, self, sculkprotect$oldEquipment, player, "remove");
            if (!stack.isEmpty()) Capture.entityChange(world, self.blockPosition(),
                    sculkprotect$beforeSwap, self, stack, player, "equip");
        }
        sculkprotect$beforeSwap = null;
        sculkprotect$oldEquipment = ItemStack.EMPTY;
    }

    @Inject(method = "causeDamage", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/ArmorStand;kill()V"))
//? if <1.21 {
    private void sculkprotect$recordCauseDamage(DamageSource source, float amount, CallbackInfo callback) {
//?} else {
/*
    private void sculkprotect$recordCauseDamage(ServerLevel level, DamageSource source, float amount, CallbackInfo callback) {
*/
//?}
        ArmorStand self = (ArmorStand) (Object) this;
        if (Capture.active() && self.level() instanceof ServerLevel world) {
            Capture.killed(world, self.blockPosition(), self, source);
        }
    }

    @Inject(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/ArmorStand;kill()V"))
    private void sculkprotect$recordDirectDamage(DamageSource source, float amount,
                                         CallbackInfoReturnable<Boolean> callback) {
        ArmorStand self = (ArmorStand) (Object) this;
        if (Capture.active() && self.level() instanceof ServerLevel world) {
            Capture.killed(world, self.blockPosition(), self, source);
        }
    }
}
