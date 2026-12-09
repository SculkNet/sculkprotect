package net.sculknet.sculkprotect.mixin.entities;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(targets = "net.minecraft.world.entity.monster.Evoker$EvokerWololoSpellGoal")
public abstract class EvokerEntityWololoGoalMixin {
    @Unique private CompoundTag sculkprotect$beforeDye;

    @Inject(method = "performSpellCasting", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/Sheep;setColor(Lnet/minecraft/world/item/DyeColor;)V"), locals = LocalCapture.CAPTURE_FAILHARD)
    private void sculkprotect$captureColor(CallbackInfo callback, Sheep sheep) {
        sculkprotect$beforeDye = Capture.active() && sheep.level() instanceof ServerLevel ? Capture.snapshot(sheep) : null;
    }

    @Inject(method = "performSpellCasting", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/Sheep;setColor(Lnet/minecraft/world/item/DyeColor;)V", shift = At.Shift.AFTER), locals = LocalCapture.CAPTURE_FAILHARD)
    private void sculkprotect$recordColor(CallbackInfo callback, Sheep sheep) {
        if (sculkprotect$beforeDye != null && sheep.level() instanceof ServerLevel world) {
            Capture.entityChange(world, sheep.blockPosition(), sculkprotect$beforeDye, sheep,
                    new ItemStack(Items.RED_DYE), null, "dye");
        }
        sculkprotect$beforeDye = null;
    }
}
