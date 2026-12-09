package net.sculknet.sculkprotect;

import net.sculknet.sculkprotect.api.SculkProtectApi;
import net.sculknet.sculkprotect.core.SculkProtectRuntime;

/** Static compatibility entry point for Java extensions. */
public final class SculkProtect {
    public static final String MOD_ID = "sculkprotect";

    private SculkProtect() {
    }

    public static SculkProtectApi getApi() {
        SculkProtectApi value = SculkProtectRuntime.publicApi();
        if (value == null) {
            throw new IllegalStateException("SculkProtect API is not initialized");
        }
        return value;
    }
}
