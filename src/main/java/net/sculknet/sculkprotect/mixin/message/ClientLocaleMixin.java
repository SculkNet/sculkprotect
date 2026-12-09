package net.sculknet.sculkprotect.mixin.message;

import net.minecraft.network.protocol.game.ServerboundClientInformationPacket;
import net.minecraft.server.level.ServerPlayer;
import net.sculknet.sculkprotect.message.ClientLocale;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ClientLocaleMixin implements ClientLocale {
    @Unique
    private String sculkprotect$language = "en_us";

    @Inject(method = "updateOptions", at = @At("HEAD"))
    private void sculkprotect$readLanguage(ServerboundClientInformationPacket options, CallbackInfo callback) {
        sculkprotect$language = options.language();
    }

    @Override
    public String sculkprotect$language() {
        return sculkprotect$language;
    }
}
