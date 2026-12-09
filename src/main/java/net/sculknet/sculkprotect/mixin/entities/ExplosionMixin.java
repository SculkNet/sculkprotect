package net.sculknet.sculkprotect.mixin.entities;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.HookContext;
import net.sculknet.sculkprotect.hook.PlayerCausable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Explosion.class)
abstract class ExplosionMixin {
    @WrapMethod(method = "finalizeExplosion")
    private void sculkprotect$recordExplosion(boolean particles, Operation<Void> original) {
        Explosion explosion = (Explosion) (Object) this;
        Entity direct = explosion.getDirectSourceEntity();
        Entity player = direct instanceof PlayerCausable source ? source.sculkprotect$causingPlayer() : null;
        if (player == null) {
            player = explosion.getIndirectSourceEntity();
        }
        String source = direct == null || Capture.profile(direct) != null ? "explosion"
                : BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType()).getPath();
        new HookContext(source, Capture.profile(player)).capture(() -> original.call(particles));
    }
}
