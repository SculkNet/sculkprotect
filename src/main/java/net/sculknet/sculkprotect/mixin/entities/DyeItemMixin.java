package net.sculknet.sculkprotect.mixin.entities;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DyeItem.class)
public abstract class DyeItemMixin {
    @Unique private CompoundTag sculkprotect$beforeSheepDye;

    @Inject(method = "interactLivingEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/Sheep;setColor(Lnet/minecraft/world/item/DyeColor;)V"))
    private void sculkprotect$captureSheepDye(ItemStack stack, Player player, LivingEntity target, InteractionHand hand,
                                       CallbackInfoReturnable<InteractionResult> callback) {
        sculkprotect$beforeSheepDye = Capture.active() && player.level() instanceof ServerLevel
                && target instanceof Sheep ? Capture.snapshot(target) : null;
    }

    @Inject(method = "interactLivingEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/Sheep;setColor(Lnet/minecraft/world/item/DyeColor;)V", shift = At.Shift.AFTER))
    private void sculkprotect$recordSheepDye(ItemStack stack, Player player, LivingEntity target, InteractionHand hand,
                                      CallbackInfoReturnable<InteractionResult> callback) {
        if (sculkprotect$beforeSheepDye != null && target instanceof Sheep sheep
                && player.level() instanceof ServerLevel world) {
            Capture.entityChange(world, sheep.blockPosition(), sculkprotect$beforeSheepDye, sheep,
                    stack.copy(), player, "dye");
        }
        sculkprotect$beforeSheepDye = null;
    }
}
