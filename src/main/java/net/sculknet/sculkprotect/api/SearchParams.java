package net.sculknet.sculkprotect.api;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public record SearchParams(
        BoundingBox bounds,
        Instant before,
        Instant after,
        Boolean rolledBack,
        Set<Filter<String>> actions,
        Set<Filter<ResourceLocation>> objects,
        Set<Filter<String>> sourceNames,
        Set<Filter<UUID>> sourcePlayerIds,
        Set<Filter<ResourceLocation>> worlds
) {
    public String specificityError(int maxRange) {
        if (bounds == null) {
            return "error.sculkprotect.unspecific.range";
        }
        if (!isGlobal(bounds)) {
            long span = Math.max((long) bounds.maxX() - bounds.minX() + 1,
                    Math.max((long) bounds.maxY() - bounds.minY() + 1,
                            (long) bounds.maxZ() - bounds.minZ() + 1));
            if ((span + 1) / 2 > maxRange) {
                return "error.sculkprotect.unspecific.range_to_big";
            }
        }
        if ((sourceNames == null || sourceNames.isEmpty())
                && (sourcePlayerIds == null || sourcePlayerIds.isEmpty()) && before == null && after == null) {
            return "error.sculkprotect.unspecific.source_or_time";
        }
        return null;
    }

    private static boolean isGlobal(BoundingBox box) {
        return box.minX() == -Integer.MAX_VALUE && box.minY() == -Integer.MAX_VALUE
                && box.minZ() == -Integer.MAX_VALUE && box.maxX() == Integer.MAX_VALUE
                && box.maxY() == Integer.MAX_VALUE && box.maxZ() == Integer.MAX_VALUE;
    }
    public SearchParams {
        bounds = copyBounds(bounds);
        actions = copyFilters(actions);
        objects = copyFilters(objects);
        sourceNames = copyFilters(sourceNames);
        sourcePlayerIds = copyFilters(sourcePlayerIds);
        worlds = copyFilters(worlds);
    }

    @Override
    public BoundingBox bounds() {
        return copyBounds(bounds);
    }

    private static BoundingBox copyBounds(BoundingBox box) {
        return box == null ? null : new BoundingBox(box.minX(), box.minY(), box.minZ(),
                box.maxX(), box.maxY(), box.maxZ());
    }

    private static <T> Set<Filter<T>> copyFilters(Set<Filter<T>> filters) {
        return filters == null ? null : Set.copyOf(filters);
    }

    public static <T> Filter<T> allow(T value) {
        return new Filter<>(value, true);
    }

    public static <T> Filter<T> deny(T value) {
        return new Filter<>(value, false);
    }

    public static Builder builder() {
        return new Builder();
    }

    public record Filter<T>(T value, boolean allowed) {
    }

    public static final class Builder {
        private BoundingBox bounds;
        private Instant before;
        private Instant after;
        private Boolean rolledBack;
        private Set<Filter<String>> actions;
        private Set<Filter<ResourceLocation>> objects;
        private Set<Filter<String>> sourceNames;
        private Set<Filter<UUID>> sourcePlayerIds;
        private Set<Filter<ResourceLocation>> worlds;

        public Builder bounds(BoundingBox value) {
            bounds = value;
            return this;
        }

        public Builder before(Instant value) {
            before = value;
            return this;
        }

        public Builder after(Instant value) {
            after = value;
            return this;
        }

        public Builder rolledBack(Boolean value) {
            rolledBack = value;
            return this;
        }

        public Builder actions(Set<Filter<String>> value) {
            actions = value;
            return this;
        }

        public Builder objects(Set<Filter<ResourceLocation>> value) {
            objects = value;
            return this;
        }

        public Builder sourceNames(Set<Filter<String>> value) {
            sourceNames = value;
            return this;
        }

        public Builder sourcePlayerIds(Set<Filter<UUID>> value) {
            sourcePlayerIds = value;
            return this;
        }

        public Builder worlds(Set<Filter<ResourceLocation>> value) {
            worlds = value;
            return this;
        }

        public SearchParams build() {
            return new SearchParams(bounds, before, after, rolledBack, actions, objects,
                    sourceNames, sourcePlayerIds, worlds);
        }
    }
}
