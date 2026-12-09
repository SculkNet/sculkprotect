package net.sculknet.sculkprotect.config;

import com.moandjiezana.toml.Toml;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

public final class SculkProtectConfig {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long CHECK_INTERVAL_NANOS = 1_000_000_000L;

    private final Path file;
    private final Toml defaults;
    private String previousText;
    private volatile long lastCheck = System.nanoTime();
    private volatile Values current;
    private volatile Toml local;

    public SculkProtectConfig(Path configDirectory) throws IOException {
        file = configDirectory.resolve("sculkprotect.toml");
        byte[] bundled;
        try (InputStream input = SculkProtectConfig.class.getResourceAsStream("/sculkprotect.toml")) {
            bundled = Objects.requireNonNull(input, "Missing bundled sculkprotect.toml").readAllBytes();
        }

        defaults = new Toml().read(new StringReader(new String(bundled, StandardCharsets.UTF_8)));
        Files.createDirectories(configDirectory);
        if (Files.notExists(file)) {
            Path legacy = configDirectory.resolve("ledger.toml");
            if (Files.exists(legacy)) {
                try {
                    String legacyText = Files.readString(legacy);
                    Values parsed = parse(legacyText);
                    Files.writeString(file, legacyText, java.nio.file.StandardOpenOption.CREATE_NEW);
                    previousText = legacyText;
                    current = parsed;
                    LOGGER.info("Migrated legacy config {} to {}", legacy, file);
                    return;
                } catch (IOException | RuntimeException error) {
                    LOGGER.warn("Could not migrate legacy config {}; using defaults", legacy, error);
                }
            }
            Files.write(file, bundled, java.nio.file.StandardOpenOption.CREATE_NEW);
            LOGGER.info("Created {}", file);
        }

        previousText = Files.readString(file);
        current = parse(previousText);
    }

    public Values values() {
        if (System.nanoTime() - lastCheck >= CHECK_INTERVAL_NANOS) {
            reload();
        }
        return current;
    }

    private synchronized void reload() {
        long now = System.nanoTime();
        if (now - lastCheck < CHECK_INTERVAL_NANOS) {
            return;
        }
        lastCheck = now;
        try {
            String text = Files.readString(file);
            if (!text.equals(previousText)) {
                previousText = text;
                current = parse(text);
            }
        } catch (IOException | RuntimeException error) {
            LOGGER.warn("Could not reload {}", file, error);
        }
    }

    public Object extensionValue(String key) {
        values();
        String override = override(key);
        if (override != null) {
            return override;
        }
        Toml snapshot = local;
        return snapshot.contains(key) ? rawValue(snapshot, key) : rawValue(defaults, key);
    }

    private static Object rawValue(Toml toml, String key) {
        Object value = toml.toMap();
        for (String part : key.split("\\.")) {
            if (!(value instanceof java.util.Map<?, ?> table)) {
                return null;
            }
            value = table.get(part);
        }
        return value;
    }

    private static String override(String key) {
        String property = System.getProperty(key);
        return property != null ? property : System.getenv(key.toUpperCase(Locale.ROOT).replace('.', '_'));
    }

    private Values parse(String text) {
        Toml next = new Toml().read(new StringReader(text));
        Settings settings = new Settings(next);
        Values values = new Values(
                new Database(
                        settings.integer("database.queueTimeoutMin", 0, Long.MAX_VALUE),
                        settings.integer("database.queueCheckDelaySec", 1, Long.MAX_VALUE),
                        settings.integer("database.autoPurgeDays", Integer.MIN_VALUE),
                        settings.integer("database.batchSize", 1),
                        settings.integer("database.batchDelay", 0),
                        settings.optionalPath("database.location"),
                        settings.bool("database.updateSchema"),
                        settings.bool("database.logSQL")),
                new Search(
                        settings.integer("search.pageSize", 1),
                        (int) settings.integer("search.purgePermissionLevel", 0, 4),
                        settings.zone("search.timeZone"),
                        settings.integer("search.maxRange", 0)),
                new Actions(
                        settings.list("actions.typeBlacklist", Function.identity()),
                        settings.list("actions.worldBlacklist", ResourceLocation::new),
                        settings.list("actions.objectBlacklist", ResourceLocation::new),
                        settings.list("actions.sourceBlacklist", Function.identity())),
                new Colors(
                        settings.color("color.primary"), settings.color("color.primaryVariant"),
                        settings.color("color.secondary"), settings.color("color.secondaryVariant"),
                        settings.color("color.light")),
                settings.bool("networking.networking")
        );
        local = next;
        return values;
    }

    private final class Settings {
        private final Toml local;

        private Settings(Toml local) {
            this.local = local;
        }

        private <T> T typed(String key, Function<Toml, T> getter) {
            T value = local.contains(key) ? getter.apply(local) : getter.apply(defaults);
            if (value == null) {
                throw invalid(key, "a value is required");
            }
            return value;
        }

        private long integer(String key, long min, long max) {
            String override = override(key);
            long value;
            try {
                value = override == null ? typed(key, toml -> toml.getLong(key)) : Long.parseLong(override);
            } catch (ClassCastException | NumberFormatException error) {
                throw invalid(key, "expected an integer");
            }
            if (value < min || value > max) {
                throw invalid(key, "expected an integer between " + min + " and " + max);
            }
            return value;
        }

        private int integer(String key, int min) {
            return (int) integer(key, min, Integer.MAX_VALUE);
        }

        private boolean bool(String key) {
            String override = override(key);
            try {
                if (override == null) {
                    return typed(key, toml -> toml.getBoolean(key));
                }
                if ("true".equalsIgnoreCase(override) || "false".equalsIgnoreCase(override)) {
                    return Boolean.parseBoolean(override);
                }
            } catch (ClassCastException error) {
                throw invalid(key, "expected true or false");
            }
            throw invalid(key, "expected true or false");
        }

        private String string(String key) {
            String override = override(key);
            try {
                return override == null ? typed(key, toml -> toml.getString(key)) : override;
            } catch (ClassCastException error) {
                throw invalid(key, "expected text");
            }
        }

        private Path optionalPath(String key) {
            String override = override(key);
            if (override == null && !local.contains(key) && !defaults.contains(key)) {
                return null;
            }
            try {
                return Path.of(string(key));
            } catch (java.nio.file.InvalidPathException error) {
                throw invalid(key, "expected a valid directory path");
            }
        }

        private ZoneId zone(String key) {
            try {
                return ZoneId.of(string(key));
            } catch (DateTimeException error) {
                throw invalid(key, "expected a time zone ID");
            }
        }

        private int color(String key) {
            String value = string(key);
            if (!value.matches("#[0-9A-Fa-f]{6}")) {
                throw invalid(key, "expected a color in #RRGGBB form");
            }
            return Integer.parseInt(value.substring(1), 16);
        }

        private <T> Set<T> list(String key, Function<String, T> convert) {
            String override = override(key);
            try {
                List<?> entries;
                if (override == null) {
                    entries = typed(key, toml -> toml.getList(key));
                } else if (override.stripLeading().startsWith("[")) {
                    entries = new Toml().read(new StringReader("items = " + override)).getList("items");
                } else {
                    entries = override.isBlank() ? List.of() : Arrays.stream(override.split(",", -1))
                            .map(String::strip).toList();
                }
                Set<T> result = new LinkedHashSet<>();
                for (Object entry : entries) {
                    result.add(convert.apply((String) entry));
                }
                return Set.copyOf(result);
            } catch (RuntimeException error) {
                throw new IllegalArgumentException(key + " must be a list of valid text values", error);
            }
        }

        private IllegalArgumentException invalid(String key, String reason) {
            return new IllegalArgumentException(key + ": " + reason);
        }
    }

    public record Values(Database database, Search search, Actions actions, Colors colors, boolean networking) {
    }

    public record Database(long queueTimeoutMin, long queueCheckDelaySec, int autoPurgeDays, int batchSize,
                           int batchDelay, Path location, boolean updateSchema, boolean logSQL) {
    }

    public record Search(int pageSize, int purgePermissionLevel, ZoneId timeZone, int maxRange) {
    }

    public record Actions(Set<String> typeBlacklist, Set<ResourceLocation> worldBlacklist,
                          Set<ResourceLocation> objectBlacklist, Set<String> sourceBlacklist) {
    }

    public record Colors(int primary, int primaryVariant, int secondary, int secondaryVariant, int light) {
    }
}
