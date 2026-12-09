package net.sculknet.sculkprotect.core;

import com.mojang.logging.LogUtils;
import java.nio.file.Path;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Objects;
import javax.sql.DataSource;
//? if fabric {
import net.fabricmc.loader.api.FabricLoader;
//?}
import net.minecraft.resources.ResourceLocation;
import net.sculknet.sculkprotect.api.CommandExtension;
import net.sculknet.sculkprotect.api.ConfigSpec;
import net.sculknet.sculkprotect.api.DatabaseExtension;
import net.sculknet.sculkprotect.api.ExtensionManager;
import net.sculknet.sculkprotect.api.SculkProtectApi;
import net.sculknet.sculkprotect.api.SculkProtectExtension;
import org.slf4j.Logger;

final class ExtensionManagerImpl implements ExtensionManager {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final List<SculkProtectExtension> discoveredExtensions = new java.util.ArrayList<>();
    private final List<CommandExtension> discoveredCommands = new java.util.ArrayList<>();
    private final LinkedHashMap<String, ConfigSpec<?>> configSpecs = new LinkedHashMap<>();
    private final LinkedHashMap<String, String> configOwners = new LinkedHashMap<>();
    private volatile List<SculkProtectExtension> extensionSnapshot = List.of();
    private volatile List<CommandExtension> commandSnapshot = List.of();
    private volatile List<ConfigSpec<?>> configSpecSnapshot = List.of();

    void discover() {
//? if fabric {
        FabricLoader.getInstance().getEntrypoints("sculkprotect", SculkProtectExtension.class)
                .forEach(this::registerExtension);
//?} else {
/*
        java.util.ServiceLoader.load(SculkProtectExtension.class).forEach(this::registerExtension);
*/
//?}
    }

    void registerExtension(SculkProtectExtension extension) {
        List<ConfigSpec<?>> specs = List.copyOf(extension.getConfigSpecs());
        String extensionId = id(extension);
        for (ConfigSpec<?> spec : specs) {
            ConfigSpec<?> previous = configSpecs.putIfAbsent(spec.key(), spec);
            if (previous != null) {
                LOGGER.warn("Skipping duplicate config key {} from extension {}; already registered by extension {}",
                        spec.key(), extensionId, configOwners.get(spec.key()));
            } else {
                configOwners.put(spec.key(), extensionId);
            }
        }
        configSpecSnapshot = List.copyOf(configSpecs.values());
        discoveredExtensions.add(extension);
        extensionSnapshot = List.copyOf(discoveredExtensions);
        if (extension instanceof CommandExtension command) {
            discoveredCommands.add(command);
            commandSnapshot = List.copyOf(discoveredCommands);
        }
    }

    @Override
    public List<SculkProtectExtension> extensions() {
        return extensionSnapshot;
    }

    @Override
    public List<CommandExtension> commandExtensions() {
        return commandSnapshot;
    }

    @Override
    public List<ConfigSpec<?>> configSpecs() {
        return configSpecSnapshot;
    }

    <T> ConfigSpec<T> winningSpec(ConfigSpec<T> spec) {
        ConfigSpec<?> winner = configSpecSnapshot.stream().filter(candidate -> candidate.key().equals(spec.key())).findFirst().orElse(null);
        if (winner == null) {
            return spec;
        }
        if (winner.type() != spec.type()) {
            throw new IllegalArgumentException(spec.key() + ": type conflicts with registered spec");
        }
        @SuppressWarnings("unchecked")
        ConfigSpec<T> typedWinner = (ConfigSpec<T>) winner;
        return typedWinner;
    }

    void databaseOpened(SculkProtectApi api) {
        for (SculkProtectExtension extension : extensionSnapshot) {
            try {
                extension.onDatabaseOpen(api);
            } catch (Exception | LinkageError failure) {
                LOGGER.warn("Extension {} failed during database open", extension.getClass().getName(), failure);
            }
        }
    }

    void databaseClosed() {
        for (SculkProtectExtension extension : extensionSnapshot) {
            try {
                extension.onDatabaseClose();
            } catch (Exception | LinkageError failure) {
                LOGGER.warn("Extension {} failed during database close", extension.getClass().getName(), failure);
            }
        }
    }

    /** Returns the data source of the first database extension, or null if there is none. */
    DataSource selectDataSource(Path path) {
        DatabaseExtension selected = null;
        DataSource dataSource = null;
        for (SculkProtectExtension extension : extensionSnapshot) {
            if (!(extension instanceof DatabaseExtension database)) {
                continue;
            }
            if (selected != null) {
                LOGGER.warn("Using the data source of extension {}; skipping database extension {}", id(selected), id(database));
                continue;
            }
            selected = database;
            dataSource = Objects.requireNonNull(database.getDataSource(path), "Extension data source");
        }
        return dataSource;
    }

    private static String id(SculkProtectExtension extension) {
        ResourceLocation id = extension.getResourceLocation();
        return id == null ? "unknown" : id.toString();
    }
}
