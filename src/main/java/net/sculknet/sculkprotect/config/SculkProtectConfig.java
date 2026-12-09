package net.sculknet.sculkprotect.config;

import com.moandjiezana.toml.Toml;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.sculknet.sculkprotect.api.ConfigSpec;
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

        defaults = read(new String(bundled, StandardCharsets.UTF_8));
        Files.createDirectories(configDirectory);
        if (Files.notExists(file)) {
            Path legacy = configDirectory.resolve("ledger.toml");
            if (Files.exists(legacy)) {
                try {
                    String legacyText = Files.readString(legacy);
                    load(legacyText);
                    Files.writeString(file, legacyText, java.nio.file.StandardOpenOption.CREATE_NEW);
                    previousText = legacyText;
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
        load(previousText);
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
                load(text);
            }
        } catch (IOException | RuntimeException error) {
            LOGGER.warn("Could not reload {}", file, error);
        }
    }

    public synchronized void forceReload() throws IOException {
        String text = Files.readString(file);
        load(text);
        previousText = text;
        lastCheck = System.nanoTime();
    }

    public <T> T extensionValue(ConfigSpec<T> spec) {
        values();
        String override = override(spec.key());
        if (override != null) {
            return parseOverride(spec, override);
        }
        Object value = rawValue(local, spec.key());
        if (value == null) {
            value = rawValue(defaults, spec.key());
        }
        return value == null ? spec.defaultValue() : convert(spec, value);
    }

    /**
     * Appends missing extension defaults under new tables at the end of the file. Existing text is not changed.
     * Root keys and specs without a default are not written.
     */
    public synchronized void writeExtensionDefaults(List<ConfigSpec<?>> specs) {
        List<ConfigSpec<?>> writable = writableSpecs(specs);
        if (writable.isEmpty()) {
            return;
        }
        try {
            String text = Files.readString(file);
            String candidate = appendMissingTables(text, writable);
            if (candidate.equals(text)) {
                return;
            }
            Toml next = read(candidate);
            Values values = parse(next);
            if (!replaceFile(text, candidate)) {
                return;
            }
            previousText = candidate;
            publish(next, values);
            LOGGER.info("Added extension defaults to {}", file);
        } catch (IOException | RuntimeException error) {
            LOGGER.warn("Could not add extension defaults to {}", file, error);
        }
    }

    private List<ConfigSpec<?>> writableSpecs(List<ConfigSpec<?>> specs) {
        Set<String> builtIn = new HashSet<>();
        // This built-in key is optional, so the bundled file does not set it.
        builtIn.add("database.location");
        collectKeys(defaults.toMap(), "", builtIn);
        Set<String> scalars = new HashSet<>(builtIn);
        specs.forEach(spec -> scalars.add(spec.key()));

        Set<String> seen = new HashSet<>();
        List<ConfigSpec<?>> writable = new ArrayList<>();
        for (ConfigSpec<?> spec : specs) {
            String key = spec.key();
            if (!seen.add(key)) {
                LOGGER.warn("Skipping duplicate extension config key {}", key);
            } else if (builtIn.contains(key) || rawValue(defaults, key) != null) {
                LOGGER.warn("Skipping extension config key {} because it collides with a built-in key", key);
            } else if (hasScalarParent(key, scalars)) {
                LOGGER.warn("Skipping extension config key {} because a parent of it is a value, not a table", key);
            } else if (key.indexOf('.') >= 0 && spec.defaultValue() != null) {
                writable.add(spec);
            }
        }
        return writable;
    }

    private static void collectKeys(Map<?, ?> table, String prefix, Set<String> keys) {
        table.forEach((name, value) -> {
            if (value instanceof Map<?, ?> child) {
                collectKeys(child, prefix + name + ".", keys);
            } else {
                keys.add(prefix + name);
            }
        });
    }

    private static boolean hasScalarParent(String key, Set<String> scalars) {
        for (int dot = key.indexOf('.'); dot >= 0; dot = key.indexOf('.', dot + 1)) {
            if (scalars.contains(key.substring(0, dot))) {
                return true;
            }
        }
        return false;
    }

    private static String appendMissingTables(String text, List<ConfigSpec<?>> specs) {
        Toml existing = read(text);
        // Sorted order puts each parent table before its child tables.
        Map<String, Map<String, String>> tables = new TreeMap<>();
        for (ConfigSpec<?> spec : specs) {
            collectMissing(existing, spec, tables);
        }
        if (tables.isEmpty()) {
            return text;
        }
        String newline = text.contains("\r\n") ? "\r\n" : "\n";
        StringBuilder candidate = new StringBuilder(text);
        if (!text.isEmpty() && !text.endsWith("\n")) {
            candidate.append(newline);
        }
        tables.forEach((table, entries) -> {
            candidate.append(newline).append('[').append(tableHeader(existing.toMap(), table)).append(']').append(newline);
            entries.forEach((name, value) -> candidate.append(name).append(" = ").append(value).append(newline));
        });
        return candidate.toString();
    }

    private static String tableHeader(Map<?, ?> root, String table) {
        StringBuilder header = new StringBuilder();
        Object value = root;
        for (String part : table.split("\\.")) {
            String spelling = findSegment(value, part);
            if (!header.isEmpty()) {
                header.append('.');
            }
            header.append(spelling);
            value = value instanceof Map<?, ?> map ? map.get(spelling) : null;
        }
        return header.toString();
    }

    private static String findSegment(Object value, String part) {
        if (!(value instanceof Map<?, ?> table)) {
            return part;
        }
        for (String spelling : List.of(part, "\"" + part + "\"", "'" + part + "'")) {
            if (table.containsKey(spelling)) {
                return spelling;
            }
        }
        return part;
    }

    private static void collectMissing(Toml existing, ConfigSpec<?> spec, Map<String, Map<String, String>> tables) {
        String key = spec.key();
        if (hasAmbiguousPath(existing.toMap(), key)) {
            LOGGER.warn("Skipping extension config key {} because both spellings exist for a path segment", key);
            return;
        }
        int dot = key.lastIndexOf('.');
        String table = key.substring(0, dot);
        if (conflictsWithFile(existing, key)) {
            LOGGER.warn("Skipping extension config key {} because it conflicts with a value or table in the file", key);
            return;
        }
        if (rawValue(existing, table) != null) {
            if (rawValue(existing, key) == null) {
                LOGGER.warn("Config key {} is missing; using its default. Add it under [{}] to change it", key, table);
            }
            return;
        }
        String value = tomlValue(spec.defaultValue());
        if (value == null) {
            LOGGER.warn("Could not write the default of config key {}; using it without a file entry", key);
            return;
        }
        tables.computeIfAbsent(table, ignored -> new LinkedHashMap<>()).put(key.substring(dot + 1), value);
    }

    private static boolean conflictsWithFile(Toml existing, String key) {
        for (int dot = key.indexOf('.'); dot >= 0; dot = key.indexOf('.', dot + 1)) {
            Object parent = rawValue(existing, key.substring(0, dot));
            if (parent != null && !(parent instanceof Map<?, ?>)) {
                return true;
            }
        }
        return rawValue(existing, key) instanceof Map<?, ?>;
    }

    // Returns null for a string that the TOML parser cannot read back unchanged.
    private static String tomlValue(Object value) {
        if (!(value instanceof String text)) {
            return value.toString();
        }
        String quoted = quote(text);
        try {
            return text.equals(read("value = " + quoted + "\n").getString("value")) ? quoted : null;
        } catch (RuntimeException error) {
            return null;
        }
    }

    private static String quote(String text) {
        StringBuilder quoted = new StringBuilder("\"");
        for (char character : text.toCharArray()) {
            switch (character) {
                case '"' -> quoted.append("\\\"");
                case '\\' -> quoted.append("\\\\");
                case '\b' -> quoted.append("\\b");
                case '\t' -> quoted.append("\\t");
                case '\n' -> quoted.append("\\n");
                case '\f' -> quoted.append("\\f");
                case '\r' -> quoted.append("\\r");
                default -> appendCharacter(quoted, character);
            }
        }
        return quoted.append('"').toString();
    }

    private static void appendCharacter(StringBuilder quoted, char character) {
        if (Character.isISOControl(character)) {
            quoted.append(String.format(Locale.ROOT, "\\u%04X", (int) character));
        } else {
            quoted.append(character);
        }
    }

    private boolean replaceFile(String original, String text) throws IOException {
        Path target = file.toRealPath();
        Path temporary = Files.createTempFile(target.getParent(), "sculkprotect", ".tmp");
        try {
            // Copy first, so that the new file keeps the permissions of the old file.
            Files.copy(target, temporary, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
            Files.writeString(temporary, text);
            if (!Files.readString(target).equals(original)) {
                LOGGER.warn("Config file {} changed while extension defaults were being written; keeping in-memory defaults", target);
                return false;
            }
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException error) {
                LOGGER.warn("Atomic replacement is not supported for {}; keeping in-memory defaults", target);
                return false;
            }
            return true;
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static <T> T parseOverride(ConfigSpec<T> spec, String text) {
        Class<T> type = spec.type();
        if (type == String.class) {
            return type.cast(text);
        }
        if (type == Integer.class) {
            try {
                return type.cast(Integer.parseInt(text));
            } catch (NumberFormatException error) {
                throw invalid(spec.key(), "expected an integer");
            }
        }
        if ("true".equalsIgnoreCase(text) || "false".equalsIgnoreCase(text)) {
            return type.cast(Boolean.parseBoolean(text));
        }
        throw invalid(spec.key(), "expected true or false");
    }

    private static <T> T convert(ConfigSpec<T> spec, Object value) {
        Class<T> type = spec.type();
        if (type == Integer.class && value instanceof Long number) {
            try {
                return type.cast(Math.toIntExact(number));
            } catch (ArithmeticException error) {
                throw invalid(spec.key(), "the integer is out of range");
            }
        }
        if (!type.isInstance(value)) {
            throw invalid(spec.key(), "expected a value of type " + type.getSimpleName());
        }
        return type.cast(value);
    }

    private static IllegalArgumentException invalid(String key, String reason) {
        return new IllegalArgumentException(key + ": " + reason);
    }

    private static Object rawValue(Toml toml, String key) {
        return pathValue(toml.toMap(), key);
    }

    private static Object pathValue(Map<?, ?> root, String key) {
        Object value = root;
        for (String part : key.split("\\.")) {
            if (!(value instanceof Map<?, ?> table)) {
                return null;
            }
            String quoted = "\"" + part + "\"";
            String singleQuoted = "'" + part + "'";
            boolean bareExists = table.containsKey(part);
            boolean quotedExists = table.containsKey(quoted);
            boolean singleQuotedExists = table.containsKey(singleQuoted);
            if ((bareExists && quotedExists) || (bareExists && singleQuotedExists) || (quotedExists && singleQuotedExists)) {
                value = table.get(part);
            } else {
                value = bareExists ? table.get(part) : quotedExists ? table.get(quoted) : table.get(singleQuoted);
            }
        }
        return value;
    }

    private static boolean hasAmbiguousPath(Map<?, ?> root, String key) {
        Object value = root;
        for (String part : key.split("\\.")) {
            if (!(value instanceof Map<?, ?> table)) {
                return false;
            }
            String quoted = "\"" + part + "\"";
            String singleQuoted = "'" + part + "'";
            boolean bareExists = table.containsKey(part);
            boolean quotedExists = table.containsKey(quoted);
            boolean singleQuotedExists = table.containsKey(singleQuoted);
            if ((bareExists && quotedExists) || (bareExists && singleQuotedExists) || (quotedExists && singleQuotedExists)) {
                return true;
            }
            value = bareExists ? table.get(part) : quotedExists ? table.get(quoted) : table.get(singleQuoted);
        }
        return false;
    }

    private static String override(String key) {
        String property = System.getProperty(key);
        return property != null ? property : System.getenv(key.toUpperCase(Locale.ROOT).replace('.', '_'));
    }

    private static Toml read(String text) {
        return new Toml().read(new StringReader(text));
    }

    private void load(String text) {
        Toml next = read(text);
        publish(next, parse(next));
    }

    private void publish(Toml next, Values values) {
        local = next;
        current = values;
    }

    private Values parse(Toml next) {
        Settings settings = new Settings(next);
        String type = settings.string("database.type");
        if (!Set.of("sqlite", "mysql", "mariadb", "postgresql").contains(type)) {
            throw invalid("database.type", "expected sqlite, mysql, mariadb or postgresql");
        }
        return new Values(
                new Database(
                        type,
                        settings.string("database.host"),
                        (int) settings.integer("database.port", 1, 65535),
                        settings.string("database.database"),
                        settings.string("database.username"),
                        settings.string("database.password"),
                        settings.string("database.properties"),
                        (int) settings.integer("database.maxPoolSize", 1, 64),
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
                        settings.bool("actions.logChat"),
                        settings.bool("actions.logCommands"),
                        settings.bool("actions.logEntitySpawns"),
                        settings.list("actions.typeBlacklist", Function.identity()),
//? if <1.21 {
                        settings.list("actions.worldBlacklist", ResourceLocation::new),
                        settings.list("actions.objectBlacklist", ResourceLocation::new),
//?} else {
/*
                        settings.list("actions.worldBlacklist", ResourceLocation::parse),
                        settings.list("actions.objectBlacklist", ResourceLocation::parse),
*/
//?}
                        settings.list("actions.sourceBlacklist", Function.identity())),
                new Colors(
                        settings.color("color.primary"), settings.color("color.primaryVariant"),
                        settings.color("color.secondary"), settings.color("color.secondaryVariant"),
                        settings.color("color.light")),
                settings.bool("networking.networking")
        );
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
    }

    public record Values(Database database, Search search, Actions actions, Colors colors, boolean networking) {
    }

    public record Database(String type, String host, int port, String database, String username,
                           String password, String properties, int maxPoolSize, long queueTimeoutMin, long queueCheckDelaySec, int autoPurgeDays, int batchSize,
                           int batchDelay, Path location, boolean updateSchema, boolean logSQL) {
    }

    public record Search(int pageSize, int purgePermissionLevel, ZoneId timeZone, int maxRange) {
    }

    public record Actions(boolean logChat, boolean logCommands, boolean logEntitySpawns,
                          Set<String> typeBlacklist, Set<ResourceLocation> worldBlacklist,
                          Set<ResourceLocation> objectBlacklist, Set<String> sourceBlacklist) {
    }

    public record Colors(int primary, int primaryVariant, int secondary, int secondaryVariant, int light) {
    }
}
