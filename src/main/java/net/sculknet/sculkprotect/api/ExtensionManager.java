package net.sculknet.sculkprotect.api;

import java.util.List;

/** A read-only view of the loaded extensions. Each method returns an immutable snapshot. */
public interface ExtensionManager {
    List<SculkProtectExtension> extensions();

    List<CommandExtension> commandExtensions();

    List<ConfigSpec<?>> configSpecs();
}
