package net.sculknet.sculkprotect.mixin.entities;

//? if fabric {
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.player.Player;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Sheep.class)
public abstract class SheepMixin {
    @Unique private CompoundTag sculkprotect$beforeShear;

    @Inject(method = "mobInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/Sheep;shear(Lnet/minecraft/sounds/SoundSource;)V"))
    private void sculkprotect$captureShear(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> callback) {
        Sheep self = (Sheep) (Object) this;
        sculkprotect$beforeShear = Capture.active() && self.level() instanceof ServerLevel ? Capture.snapshot(self) : null;
    }

    @Inject(method = "mobInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/Sheep;shear(Lnet/minecraft/sounds/SoundSource;)V", shift = At.Shift.AFTER))
    private void sculkprotect$recordShear(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> callback) {
        Sheep self = (Sheep) (Object) this;
        if (sculkprotect$beforeShear != null && self.level() instanceof ServerLevel world) {
            Capture.entityChange(world, self.blockPosition(), sculkprotect$beforeShear, self, null, player, "shear");
        }
        sculkprotect$beforeShear = null;
    }
}
//?} else {
/*
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.IShearable;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ShearsItem.class)
public abstract class SheepMixin {
    @WrapOperation(method = "interactLivingEntity", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/common/IShearable;onSheared(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Ljava/util/List;"))
    private List<ItemStack> sculkprotect$captureShearing(IShearable target, Player player, ItemStack stack, Level level,
            BlockPos pos, Operation<List<ItemStack>> original) {
        if (level instanceof ServerLevel world && Capture.active() && (target instanceof Sheep || target instanceof SnowGolem)) {
            LivingEntity entity = (LivingEntity) target;
            var before = Capture.snapshot(entity);
            List<ItemStack> drops = original.call(target, player, stack, level, pos);
            Capture.entityChange(world, pos, before, entity, null, player, "shear");
            return drops;
        }
        return original.call(target, player, stack, level, pos);
    }
}
*/
//?}
