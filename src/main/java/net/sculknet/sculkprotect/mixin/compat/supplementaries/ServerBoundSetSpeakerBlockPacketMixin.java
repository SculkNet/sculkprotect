package net.sculknet.sculkprotect.mixin.compat.supplementaries;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Objects;
import net.mehvahdjukaar.supplementaries.common.block.tiles.SpeakerBlockTile;
import net.mehvahdjukaar.supplementaries.common.network.ServerBoundSetSpeakerBlockPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.FilteredText;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = ServerBoundSetSpeakerBlockPacket.class, remap = false)
public abstract class ServerBoundSetSpeakerBlockPacketMixin {
    @Shadow
    @Final
    private BlockPos pos;

    @WrapMethod(method = "updateSpeakerText")
    private void sculkprotect$editSpeaker(ServerPlayer player, FilteredText text, Operation<Void> original) {
        if (player.level() instanceof ServerLevel world && Capture.active() && world.isLoaded(pos)
                && world.getBlockEntity(pos) instanceof SpeakerBlockTile speaker) {
            BlockState state = speaker.getBlockState();
            CompoundTag oldData = Capture.snapshot(speaker);
            original.call(player, text);
            if (!Objects.equals(oldData, Capture.snapshot(speaker))) {
                Capture.block("block-change", world, pos, state, speaker.getBlockState(),
                        oldData, "player", Capture.profile(player));
            }
            return;
        }

        original.call(player, text);
    }
}
