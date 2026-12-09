package net.sculknet.sculkprotect.api;

import com.mojang.authlib.GameProfile;
import java.time.Instant;
import java.util.Objects;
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
//? if <1.21 {
    private static final ResourceLocation AIR = new ResourceLocation("minecraft", "air");
//?} else {
/*
    private static final ResourceLocation AIR = ResourceLocation.fromNamespaceAndPath("minecraft", "air");
*/
//?}

    public ActionRecord {
        Objects.requireNonNull(identifier, "identifier");
        if (identifier.isEmpty() || identifier.length() > 16) {
            throw new IllegalArgumentException("identifier must contain 1 to 16 characters");
        }
        Objects.requireNonNull(timestamp, "timestamp");
        Objects.requireNonNull(position, "position");
        position = position.immutable();
        Objects.requireNonNull(object, "object");
        Objects.requireNonNull(oldObject, "oldObject");
        Objects.requireNonNull(sourceName, "sourceName");
    }

    public static Builder builder(String identifier) {
        return new Builder(identifier);
    }

    public ActionRecord withRolledBack(boolean value) {
        return new ActionRecord(id, identifier, timestamp, position, world, object, oldObject,
                objectState, oldObjectState, sourceName, sourceProfile, extraData, value);
    }

    public static final class Builder {
        private int id = -1;
        private String identifier;
        private Instant timestamp = Instant.now();
        private BlockPos position = BlockPos.ZERO;
        private ResourceLocation world;
        private ResourceLocation object = AIR;
        private ResourceLocation oldObject = AIR;
        private String objectState;
        private String oldObjectState;
        private String sourceName = "unknown";
        private GameProfile sourceProfile;
        private String extraData;
        private boolean rolledBack;

        private Builder(String identifier) {
            this.identifier = Objects.requireNonNull(identifier, "identifier");
            if (identifier.isEmpty() || identifier.length() > 16) {
                throw new IllegalArgumentException("identifier must contain 1 to 16 characters");
            }
        }

        public Builder id(int id) {
            this.id = id;
            return this;
        }

        public Builder identifier(String identifier) {
            this.identifier = Objects.requireNonNull(identifier, "identifier");
            if (identifier.isEmpty() || identifier.length() > 16) {
                throw new IllegalArgumentException("identifier must contain 1 to 16 characters");
            }
            return this;
        }

        public Builder timestamp(Instant timestamp) {
            this.timestamp = timestamp;
            return this;
        }

        public Builder position(BlockPos position) {
            this.position = position;
            return this;
        }

        public Builder world(ResourceLocation world) {
            this.world = world;
            return this;
        }

        public Builder object(ResourceLocation object) {
            this.object = object;
            return this;
        }

        public Builder oldObject(ResourceLocation oldObject) {
            this.oldObject = oldObject;
            return this;
        }

        public Builder objectState(String objectState) {
            this.objectState = objectState;
            return this;
        }

        public Builder oldObjectState(String oldObjectState) {
            this.oldObjectState = oldObjectState;
            return this;
        }

        public Builder sourceName(String sourceName) {
            this.sourceName = sourceName;
            return this;
        }

        public Builder sourceProfile(GameProfile sourceProfile) {
            this.sourceProfile = sourceProfile;
            return this;
        }

        public Builder extraData(String extraData) {
            this.extraData = extraData;
            return this;
        }

        public Builder rolledBack(boolean rolledBack) {
            this.rolledBack = rolledBack;
            return this;
        }

        public ActionRecord build() {
            return new ActionRecord(id, identifier, timestamp, position, world, object, oldObject,
                    objectState, oldObjectState, sourceName, sourceProfile, extraData, rolledBack);
        }
    }
}
