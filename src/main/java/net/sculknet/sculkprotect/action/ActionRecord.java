package net.sculknet.sculkprotect.action;

import com.mojang.authlib.GameProfile;
import java.time.Instant;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

public record ActionRecord(
        int id,
        String identifier,
        Instant timestamp,
        BlockPos position,
        ResourceLocation world,
        ResourceLocation object,
        ResourceLocation oldObject,
        String objectState,
        String oldObjectState,
        String sourceName,
        GameProfile sourceProfile,
        String extraData,
        boolean rolledBack
) {
    private static final ResourceLocation AIR = new ResourceLocation("minecraft", "air");

    public ActionRecord {
        position = position.immutable();
    }

    public ActionRecord(String identifier) {
        this(-1, identifier, Instant.now(), BlockPos.ZERO, null, AIR, AIR,
                null, null, "unknown", null, null, false);
    }

    public ActionRecord withRolledBack(boolean value) {
        return new ActionRecord(id, identifier, timestamp, position, world, object, oldObject,
                objectState, oldObjectState, sourceName, sourceProfile, extraData, value);
    }
}
