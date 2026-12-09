package net.sculknet.sculkprotect.hook;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.block.entity.LecternBlockEntity;

public final class LecternContext {
    private static final Map<UUID, LecternBlockEntity> OPEN = new ConcurrentHashMap<>();
    private LecternContext() { }
    public static void set(UUID player, LecternBlockEntity lectern) { OPEN.put(player, lectern); }
    public static LecternBlockEntity get(UUID player) { return OPEN.get(player); }
    public static void remove(UUID player) { OPEN.remove(player); }
}
