package net.sculknet.sculkprotect.loaders.fabric;

//? if fabric {
import java.io.IOException;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.sculknet.sculkprotect.config.SculkProtectConfig;
import net.sculknet.sculkprotect.core.SculkProtectRuntime;

public final class FabricEntrypoint implements DedicatedServerModInitializer {
    @Override
    public void onInitializeServer() {
        try {
            SculkProtectConfig config = new SculkProtectConfig(FabricLoader.getInstance().getConfigDir());
            new SculkProtectRuntime(config).registerLifecycle();
        } catch (IOException error) {
            throw new IllegalStateException("Could not load config/sculkprotect.toml", error);
        }
    }
}
//?}
