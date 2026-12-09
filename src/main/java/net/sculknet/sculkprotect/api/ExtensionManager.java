package net.sculknet.sculkprotect.api;

import com.mojang.logging.LogUtils;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.sql.DataSource;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

public final class ExtensionManager {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final List<SculkProtectExtension> extensions = new CopyOnWriteArrayList<>();
    private final List<CommandExtension> commands = new CopyOnWriteArrayList<>();
    private final List<ConfigSpec> configSpecs = new CopyOnWriteArrayList<>();
    private volatile DataSource dataSource;

    public void registerExtension(SculkProtectExtension extension) {
        List<ConfigSpec> specs = List.copyOf(extension.getConfigSpecs());
        configSpecs.addAll(specs);
        extensions.add(extension);
        if (extension instanceof CommandExtension command) {
            commands.add(command);
        }
    }

    public List<SculkProtectExtension> extensions() {
        return List.copyOf(extensions);
    }

    public List<CommandExtension> commandExtensions() {
        return List.copyOf(commands);
    }

    public List<ConfigSpec> configSpecs() {
        return List.copyOf(configSpecs);
    }

    public synchronized DataSource selectDataSource(Path path) {
        dataSource = null;
        DatabaseExtension databaseExtension = null;
        for (SculkProtectExtension extension : extensions) {
            if (extension instanceof DatabaseExtension database) {
                if (databaseExtension != null) {
                    LOGGER.error("Unable to load extension {}", id(extension));
                    continue;
                }
                databaseExtension = database;
                dataSource = java.util.Objects.requireNonNull(database.getDataSource(path), "Extension data source");
            }
        }
        return dataSource;
    }

    public DataSource getDataSource() {
        return dataSource;
    }

    private static String id(SculkProtectExtension extension) {
        ResourceLocation id = extension.getResourceLocation();
        return id == null ? "unknown" : id.toString();
    }
}
