package net.sculknet.sculkprotect.mixin.compat.supplementaries;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Objects;
import net.mehvahdjukaar.supplementaries.common.block.tiles.BlackboardBlockTile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = BlackboardBlockTile.class, remap = false)
public abstract class BlackboardBlockTileMixin {
    @WrapMethod(method = "tryAcceptingClientPixels")
    private boolean sculkprotect$editBlackboard(ServerPlayer player, byte[][] pixels, Operation<Boolean> original) {
        BlackboardBlockTile self = (BlackboardBlockTile) (Object) this;
        if (!(self.getLevel() instanceof ServerLevel world) || !Capture.active()) {
            return original.call(player, pixels);
        }
        BlockState state = self.getBlockState();
        CompoundTag oldData = Capture.snapshot(self);
        boolean accepted = original.call(player, pixels);
        if (accepted && !Objects.equals(oldData, Capture.snapshot(self))) {
            Capture.block("block-change", world, self.getBlockPos(), state, self.getBlockState(),
                    oldData, "player", Capture.profile(player));
        }
        return accepted;
    }
}
