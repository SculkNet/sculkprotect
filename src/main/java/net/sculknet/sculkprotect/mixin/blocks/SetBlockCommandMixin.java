package net.sculknet.sculkprotect.mixin.blocks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.blocks.BlockInput;
import net.minecraft.core.BlockPos;
import net.minecraft.server.commands.SetBlockCommand;
import net.minecraft.server.level.ServerLevel;
import net.sculknet.sculkprotect.hook.BlockCapture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SetBlockCommand.class)
abstract class SetBlockCommandMixin {
    @WrapOperation(method = "setBlock", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/commands/arguments/blocks/BlockInput;place(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;I)Z"))
    private static boolean sculkprotect$captureCommand(BlockInput input, ServerLevel world, BlockPos pos, int flags,
                                                 Operation<Boolean> original, @Local(argsOnly = true) CommandSourceStack source) {
        return BlockCapture.observe(world, pos, "command", source.getEntity(), () -> original.call(input, world, pos, flags));
    }
}
