package net.sculknet.sculkprotect.mixin.compat.supplementaries;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import java.util.Objects;
import net.mehvahdjukaar.supplementaries.common.block.ITextHolderProvider;
import net.mehvahdjukaar.supplementaries.common.network.ServerBoundSetTextHolderPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.FilteredText;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = ServerBoundSetTextHolderPacket.class, remap = false)
public abstract class ServerBoundSetTextHolderPacketMixin {
    @Shadow @Final private BlockPos pos;

    @WrapMethod(method = "updateSignText")
    private void sculkprotect$updateTextHolder(ServerPlayer player, List<List<FilteredText>> filteredText,
                                                Operation<Void> original) {
        if (player.level() instanceof ServerLevel world && Capture.active() && world.isLoaded(pos)) {
            BlockEntity entity = world.getBlockEntity(pos);
            if (entity instanceof ITextHolderProvider) {
                BlockState state = entity.getBlockState();
                CompoundTag oldData = Capture.snapshot(entity);
                original.call(player, filteredText);
                if (!Objects.equals(oldData, Capture.snapshot(entity))) {
                    Capture.block("block-change", world, pos, state, entity.getBlockState(),
                            oldData, "player", Capture.profile(player));
                }
                return;
            }
        }
        original.call(player, filteredText);
    }
}
