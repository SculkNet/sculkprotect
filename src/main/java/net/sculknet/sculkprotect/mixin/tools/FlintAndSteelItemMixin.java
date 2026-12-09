package net.sculknet.sculkprotect.mixin.tools;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(FlintAndSteelItem.class)
abstract class FlintAndSteelItemMixin {
    @WrapMethod(method = "useOn")
    private InteractionResult sculkprotect$captureUse(UseOnContext context, Operation<InteractionResult> original) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos().immutable();
        BlockState before = level.getBlockState(pos);
        var beforeData = Capture.snapshot(level.getBlockEntity(pos));
        InteractionResult result = original.call(context);
        if (level instanceof ServerLevel world && Capture.active()) {
            BlockState after = world.getBlockState(pos);
            if (before != after || !java.util.Objects.equals(beforeData, Capture.snapshot(world.getBlockEntity(pos)))) {
                Player player = context.getPlayer();
                String source = before.getBlock() == after.getBlock()
                        ? (player == null ? "fire" : "player") : "fire";
                if (before.getBlock() == after.getBlock()) {
                    var data = Capture.snapshot(world.getBlockEntity(pos));
                    Capture.block("block-change", world, pos, before, after, data, source, Capture.profile(player));
                } else {
                    Capture.block("block-place", world, pos, Blocks.AIR.defaultBlockState(), after,
                            Capture.snapshot(world.getBlockEntity(pos)), source, Capture.profile(player));
                }
            }
        }
        return result;
    }
}
