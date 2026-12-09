package net.sculknet.sculkprotect.loaders.neoforge;

//? if neoforge {
/*
import java.io.IOException;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.sculknet.sculkprotect.config.SculkProtectConfig;
import net.sculknet.sculkprotect.core.SculkProtectRuntime;

@Mod(value = "sculkprotect", dist = Dist.DEDICATED_SERVER)
public final class NeoForgeEntrypoint {
    public NeoForgeEntrypoint(IEventBus modBus) {
        try {
            SculkProtectConfig config = new SculkProtectConfig(FMLPaths.CONFIGDIR.get());
            SculkProtectRuntime runtime = new SculkProtectRuntime(config);
            runtime.registerPayloadHandlers(modBus);
            runtime.registerLifecycle();
        } catch (IOException error) {
            throw new IllegalStateException("Could not load config/sculkprotect.toml", error);
        }
    }
}
*/
//?}
