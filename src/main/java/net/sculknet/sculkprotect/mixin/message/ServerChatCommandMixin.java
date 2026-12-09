package net.sculknet.sculkprotect.mixin.message;

import net.minecraft.network.chat.LastSeenMessages;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.sculknet.sculkprotect.hook.Capture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerChatCommandMixin {
    @Shadow
    public ServerPlayer player;

//? if <1.21 {
    @Inject(method = "performChatCommand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/commands/Commands;performCommand(Lcom/mojang/brigadier/ParseResults;Ljava/lang/String;)I"))
    private void sculkprotect$captureCommand(ServerboundChatCommandPacket packet, LastSeenMessages lastSeen,
                                             CallbackInfo ci) {
        Capture.command(player, "/" + packet.command());
    }
//?} else {
/*
    @Inject(method = "performSignedChatCommand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/commands/Commands;performCommand(Lcom/mojang/brigadier/ParseResults;Ljava/lang/String;)V"))
    private void sculkprotect$captureSignedCommand(net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket packet,
            LastSeenMessages lastSeen, CallbackInfo ci) {
        Capture.command(player, "/" + packet.command());
    }

    @Inject(method = "performUnsignedChatCommand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/commands/Commands;performCommand(Lcom/mojang/brigadier/ParseResults;Ljava/lang/String;)V"))
    private void sculkprotect$captureUnsignedCommand(String command, CallbackInfo ci) {
        Capture.command(player, "/" + command);
    }
*/
//?}
}
