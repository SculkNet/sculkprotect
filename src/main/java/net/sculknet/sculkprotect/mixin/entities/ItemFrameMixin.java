package net.sculknet.sculkprotect.mixin.entities;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemFrame.class)
public abstract class ItemFrameMixin {
    @Unique private CompoundTag sculkprotect$beforeInteraction;
    @Unique private ItemStack sculkprotect$heldStack = ItemStack.EMPTY;

    @Inject(method = "interact", at = @At("HEAD"))
    private void sculkprotect$captureInteraction(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> callback) {
        ItemFrame self = (ItemFrame) (Object) this;
        sculkprotect$beforeInteraction = Capture.active() && self.level() instanceof ServerLevel ? Capture.snapshot(self) : null;
        sculkprotect$heldStack = sculkprotect$beforeInteraction != null ? player.getItemInHand(hand).copy() : ItemStack.EMPTY;
    }

    @Inject(method = "interact", at = @At("RETURN"))
    private void sculkprotect$recordInteraction(Player player, InteractionHand hand,
                                         CallbackInfoReturnable<InteractionResult> callback) {
        ItemFrame self = (ItemFrame) (Object) this;
        if (sculkprotect$beforeInteraction != null && self.level() instanceof ServerLevel world
                && callback.getReturnValue().consumesAction()) {
            String source = sculkprotect$heldStack.isEmpty() ? "rotate" : "equip";
            Capture.entityChange(world, self.blockPosition(), sculkprotect$beforeInteraction,
                    self, source.equals("equip") ? sculkprotect$heldStack : null, player, source);
        }
        sculkprotect$beforeInteraction = null;
        sculkprotect$heldStack = ItemStack.EMPTY;
    }

    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(
            method = "dropItem(Lnet/minecraft/world/entity/Entity;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/ItemFrame;setItem(Lnet/minecraft/world/item/ItemStack;)V"))
    private void sculkprotect$recordRemoval(ItemFrame frame, ItemStack replacement,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original, Entity actor, boolean selfDrop) {
        if (Capture.active() && actor != null && !frame.getItem().isEmpty() && frame.level() instanceof ServerLevel world) {
            CompoundTag before = Capture.snapshot(frame);
            ItemStack removed = frame.getItem().copy();
            original.call(frame, replacement);
            Capture.entityChange(world, frame.blockPosition(), before, frame, removed, actor, "remove");
        } else {
            original.call(frame, replacement);
        }
    }

    @Inject(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/HangingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", ordinal = 0))
    private void sculkprotect$recordDamageKill(DamageSource source, float amount, CallbackInfoReturnable<Boolean> callback) {
        ItemFrame self = (ItemFrame) (Object) this;
        if (Capture.active() && (self.getItem().isEmpty() || source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION))
                && self.level() instanceof ServerLevel world) {
            Capture.killed(world, self.blockPosition(), self, source);
        }
    }

    @Inject(method = "survives", at = @At("RETURN"))
    private void sculkprotect$recordSurvivalKill(CallbackInfoReturnable<Boolean> callback) {
        ItemFrame self = (ItemFrame) (Object) this;
        if (Capture.active() && !callback.getReturnValue() && self.level() instanceof ServerLevel world) {
            Capture.killed(world, self.blockPosition(), self, world.damageSources().magic());
        }
    }
}
