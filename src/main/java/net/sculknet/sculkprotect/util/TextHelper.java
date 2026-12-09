package net.sculknet.sculkprotect.util;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class TextHelper {
    private TextHelper() { }

    public static Component literal(String text) { return Component.literal(text); }
    public static Component translated(String key, Object... args) { return Component.translatable(key, args); }
    public static Component appendSpace(Component base, Component part) { return base.copy().append(part).append(Component.literal(" ")); }
    public static boolean hasPlayer(CommandSourceStack source) { return source.getEntity() instanceof ServerPlayer; }
}
