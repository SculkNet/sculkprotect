package net.sculknet.sculkprotect;

import net.sculknet.sculkprotect.api.SculkProtectApi;

/** Static compatibility entry point for Java extensions. */
public final class SculkProtect {
    public static final String MOD_ID = "sculkprotect";
    private static volatile SculkProtectApi api;

    private SculkProtect() {
    }

    public static SculkProtectApi getApi() {
        SculkProtectApi value = api;
        if (value == null) {
            throw new IllegalStateException("SculkProtect API is not initialized");
        }
        return value;
    }

    public static void setApi(SculkProtectApi value) {
        api = value;
    }
}
