package net.sculknet.sculkprotect.util;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

public final class WorldHelper {
    private WorldHelper() { }

    public static ServerLevel find(MinecraftServer server, ResourceLocation dimension) {
        return dimension == null ? null : server.getLevel(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.DIMENSION, dimension));
    }
}
