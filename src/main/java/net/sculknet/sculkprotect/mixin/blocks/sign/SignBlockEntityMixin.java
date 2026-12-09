package net.sculknet.sculkprotect.mixin.blocks.sign;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SignBlockEntity.class)
abstract class SignBlockEntityMixin {
    @WrapOperation(method = "updateSignText", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/SignBlockEntity;updateText(Ljava/util/function/UnaryOperator;Z)Z"))
    private boolean sculkprotect$updateSignText(SignBlockEntity sign,
            java.util.function.UnaryOperator<net.minecraft.world.level.block.entity.SignText> update, boolean front,
            Operation<Boolean> original, Player player, boolean isFront,
            java.util.List<net.minecraft.server.network.FilteredText> messages) {
        BlockPos pos = sign.getBlockPos();
        BlockState state = sign.getBlockState();
        var oldData = Capture.snapshot(sign);
        boolean updated = original.call(sign, update, front);
        if (updated && sign.getLevel() instanceof ServerLevel world && Capture.active()) {
            Capture.block("block-change", world, pos, state, state, oldData, "player", Capture.profile(player));
        }
        return updated;
    }
}
