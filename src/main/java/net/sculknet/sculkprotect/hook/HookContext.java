package net.sculknet.sculkprotect.hook;

import com.mojang.authlib.GameProfile;
import java.util.function.Supplier;

public record HookContext(String source, GameProfile player) {
    private static final ThreadLocal<HookContext> CURRENT = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> SUPPRESSED = new ThreadLocal<>();

    public static HookContext current() {
        return CURRENT.get();
    }

    public static boolean suppressed() {
        return Boolean.TRUE.equals(SUPPRESSED.get());
    }

    public <T> T capture(Supplier<T> operation) {
        HookContext previous = CURRENT.get();
        CURRENT.set(this);
        try {
            return operation.get();
        } finally {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }

    public static <T> T withoutCapture(Supplier<T> operation) {
        boolean alreadySuppressed = suppressed();
        SUPPRESSED.set(true);
        try {
            return operation.get();
        } finally {
            if (!alreadySuppressed) {
                SUPPRESSED.remove();
            }
        }
    }
}
