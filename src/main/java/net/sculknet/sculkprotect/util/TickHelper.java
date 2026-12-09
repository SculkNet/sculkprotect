package net.sculknet.sculkprotect.util;

import java.time.Duration;

public final class TickHelper {
    private TickHelper() { }

    public static Duration duration(long ticks) {
        return Duration.ofMillis(Math.multiplyExact(ticks, 50L));
    }
}
