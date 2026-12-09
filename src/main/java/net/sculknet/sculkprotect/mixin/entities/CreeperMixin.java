package net.sculknet.sculkprotect.mixin.entities;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.PlayerCausable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Creeper.class)
public abstract class CreeperMixin implements PlayerCausable {
    @Unique private ServerPlayer sculkprotect$ignitingPlayer;

    @Inject(method = "mobInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/monster/Creeper;ignite()V"))
    private void sculkprotect$captureIgniter(Player player, InteractionHand hand,
                                      CallbackInfoReturnable<InteractionResult> callback) {
        Creeper self = (Creeper) (Object) this;
        if (Capture.active() && self.level() instanceof ServerLevel && player instanceof ServerPlayer serverPlayer) {
            sculkprotect$ignitingPlayer = serverPlayer;
        }
    }

    @Override
    public ServerPlayer sculkprotect$causingPlayer() {
        if (sculkprotect$ignitingPlayer != null) return sculkprotect$ignitingPlayer;
        LivingEntity target = ((Creeper) (Object) this).getTarget();
        return target instanceof ServerPlayer player ? player : null;
    }
}
