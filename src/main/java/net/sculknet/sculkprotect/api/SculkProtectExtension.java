package net.sculknet.sculkprotect.api;

import java.util.List;
import net.minecraft.resources.ResourceLocation;

public interface SculkProtectExtension {
    ResourceLocation getResourceLocation();

    default List<ConfigSpec> getConfigSpecs() {
        return List.of();
    }
}
