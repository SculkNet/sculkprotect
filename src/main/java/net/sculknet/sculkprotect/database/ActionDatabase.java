package net.sculknet.sculkprotect.database;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.sql.DataSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.sculknet.sculkprotect.api.ActionRecord;
import net.sculknet.sculkprotect.api.SearchParams;
import net.sculknet.sculkprotect.api.SearchResult;
import org.slf4j.Logger;

public final class ActionDatabase implements AutoCloseable {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss.SSS", Locale.ROOT)
            .withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter STORED_TIME = new DateTimeFormatterBuilder()
            .appendPattern("uuuu-MM-dd HH:mm:ss")
            .optionalStart().appendFraction(ChronoField.NANO_OF_SECOND, 0, 9, true).optionalEnd()
            .toFormatter(Locale.ROOT);
    private static final String SELECT_ACTIONS = """
            SELECT a.*, types.action_identifier AS action_type, worlds.identifier AS dimension,
                   current_object.identifier AS current_object, old_object.identifier AS old_object,
                   sources.name AS source_name, players.player_id AS player_uuid, players.player_name
            FROM actions a
            JOIN ActionResourceLocations types ON types.id = a.action_id
            JOIN worlds ON worlds.id = a.world_id
            JOIN ObjectResourceLocations current_object ON current_object.id = a.object_id
            JOIN ObjectResourceLocations old_object ON old_object.id = a.old_object_id
            JOIN sources ON sources.id = a.source
            LEFT JOIN players ON players.id = a.player_id
            """;

    private final DataSource source;
    private final Path directory;
    private final boolean sqlite;
    private final BooleanSupplier saveAllowed;
    private final BooleanSupplier logSql;
    private final Predicate<String> registeredType;
    private final ExecutorService writerExecutor;
    private final ExecutorService readerExecutor;
    private final ThreadLocal<Connection> persistentConnection = new ThreadLocal<>();
    private final Set<Connection> openConnections = ConcurrentHashMap.newKeySet();
    private final Map<Lookup, Map<Object, Integer>> cache = new EnumMap<>(Lookup.class);
    private final Set<CompletableFuture<?>> pending = ConcurrentHashMap.newKeySet();
    private volatile boolean closed;
    private volatile String databaseType;
    private volatile boolean integerTimestamps = true;

    public ActionDatabase(DataSource source, Path directory, BooleanSupplier saveAllowed,
                          BooleanSupplier logSql, Predicate<String> registeredType) {
        this.directory = directory;
        sqlite = source == null;
        if (sqlite) {
            org.sqlite.SQLiteDataSource local = new org.sqlite.SQLiteDataSource();
            local.setUrl("jdbc:sqlite:" + directory.resolve("sculkprotect.sqlite").toAbsolutePath());
            this.source = local;
        } else {
            this.source = source;
        }
        this.saveAllowed = saveAllowed;
        this.logSql = logSql;
        this.registeredType = registeredType;
        writerExecutor = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "SculkProtect DB Writer");
            thread.setDaemon(true);
            return thread;
        });
        AtomicInteger readerNumber = new AtomicInteger(1);
        readerExecutor = Executors.newFixedThreadPool(2, task -> {
            Thread thread = new Thread(task, "SculkProtect DB Reader-" + readerNumber.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        });
        for (Lookup lookup : Lookup.values()) {
            cache.put(lookup, new ConcurrentHashMap<>());
        }
    }

    public void open(boolean updateSchema) throws SQLException {
        if (sqlite) {
            migrateLegacyDatabase();
        }
        try (Connection connection = openConnection(false)) {
            Schema.open(connection, updateSchema, LOGGER);
            databaseType = connection.getMetaData().getDatabaseProductName();
            integerTimestamps = Schema.usesIntegerTimestamps(connection);
        }
    }

    private void migrateLegacyDatabase() {
        Path target = directory.resolve("sculkprotect.sqlite");
        Path legacy = directory.resolve("ledger.sqlite");
        if (Files.exists(target) || Files.notExists(legacy)) {
            return;
        }
        try {
            Files.createDirectories(directory);
            Files.copy(legacy, target);
            copyIfExists(directory.resolve("ledger.sqlite-wal"), directory.resolve("sculkprotect.sqlite-wal"));
            copyIfExists(directory.resolve("ledger.sqlite-shm"), directory.resolve("sculkprotect.sqlite-shm"));
            LOGGER.info("Migrated legacy database {} to {}", legacy, target);
        } catch (IOException error) {
            deleteQuietly(target);
            deleteQuietly(directory.resolve("sculkprotect.sqlite-wal"));
            deleteQuietly(directory.resolve("sculkprotect.sqlite-shm"));
            LOGGER.warn("Could not migrate legacy database {} to {}", legacy, target, error);
        }
    }

    private static void copyIfExists(Path from, Path to) throws IOException {
        if (Files.exists(from)) {
            Files.copy(from, to);
        }
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
        }
    }

    public String databaseType() {
        return databaseType;
    }

    public CompletableFuture<Void> registerType(String identifier) {
        return submitWrite(tx -> {
            tx.store(Lookup.ACTION, identifier);
            return null;
        });
    }

    public CompletableFuture<Void> warmUp(Collection<ResourceLocation> identifiers) {
        return submitWrite(tx -> {
            for (Lookup lookup : Lookup.values()) {
                tx.load(lookup);
            }
            for (ResourceLocation identifier : identifiers) {
                tx.store(Lookup.OBJECT, identifier.toString());
            }
            return null;
        });
    }

    public CompletableFuture<Void> insertBatch(List<ActionRecord> records) {
        List<ActionRecord> batch = List.copyOf(records);
        return submitWrite(tx -> {
            String sql = """
                    INSERT INTO actions(action_id, time, x, y, z, world_id, object_id, old_object_id,
                                        block_state, old_block_state, source, player_id, extra_data, rolled_back)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement statement = tx.connection.prepareStatement(sql)) {
                for (ActionRecord record : batch) {
                    ResourceLocation world = record.world() == null ? Level.OVERWORLD.location() : record.world();
                    BlockPos pos = record.position();
                    Integer player = record.sourceProfile() == null ? null : tx.player(record.sourceProfile(), false);
                    tx.bind(statement, sql, tx.store(Lookup.ACTION, record.identifier()), encodeTime(record.timestamp()),
                            pos.getX(), pos.getY(), pos.getZ(), tx.store(Lookup.WORLD, world.toString()),
                            tx.store(Lookup.OBJECT, record.object().toString()),
                            tx.store(Lookup.OBJECT, record.oldObject().toString()),
                            record.objectState(), record.oldObjectState(), tx.store(Lookup.SOURCE, record.sourceName()),
                            player, record.extraData(), record.rolledBack());
                    statement.addBatch();
                }
                statement.executeBatch();
            }
            return null;
        });
    }

    public CompletableFuture<SearchResult> search(SearchParams params, int page, int pageSize) {
        if (pageSize < 1) {
            throw new IllegalArgumentException("pageSize must be positive");
        }
        return submitRead(tx -> {
            Where where = tx.filter(params);
            long count = tx.count(where);
            int total = (int) Math.min(Integer.MAX_VALUE, count == 0 ? 0 : (count - 1) / pageSize + 1);
            if (count == 0 || page > total) {
                return new SearchResult(List.of(), params, page, total);
            }
            long offset = (Math.max(1L, page) - 1) * pageSize;
            List<ActionRecord> records = tx.actions(where, " ORDER BY a.id DESC LIMIT ? OFFSET ?", pageSize, offset);
            return new SearchResult(records, params, page, total);
        });
    }

    public CompletableFuture<SearchResult> inspect(ResourceLocation world, BlockPos position, int page, int pageSize) {
        BoundingBox bounds = new BoundingBox(position.getX(), position.getY(), position.getZ(),
                position.getX(), position.getY(), position.getZ());
        return search(SearchParams.builder().bounds(bounds).worlds(Set.of(SearchParams.allow(world))).build(), page, pageSize);
    }

    public CompletableFuture<Long> count(SearchParams params) {
        return submitRead(tx -> tx.count(tx.filter(params)));
    }

    public CompletableFuture<List<ActionRecord>> selectReversal(SearchParams params, boolean restore) {
        return selectReversal(params, restore, Set.of());
    }

    public CompletableFuture<List<ActionRecord>> selectReversal(SearchParams params, boolean restore, Set<Integer> ids) {
        return submitRead(tx -> tx.selectReversal(params, restore, ids));
    }

    public CompletableFuture<Void> setRolledBack(Collection<Integer> ids, boolean rolledBack) {
        List<Integer> copy = List.copyOf(ids);
        return submitWrite(tx -> {
            tx.setRolledBack(copy, rolledBack);
            return null;
        });
    }

    public CompletableFuture<Integer> purge(SearchParams params) {
        return submitWrite(tx -> {
            Where where = tx.filter(params);
            return tx.update("DELETE FROM actions" + where.sql().replace("a.", "actions."),
                    where.arguments.toArray());
        }).thenCompose(deleted -> {
            if (!sqlite || deleted <= 0) {
                return CompletableFuture.completedFuture(deleted);
            }
            return optimize().handle((ignored, error) -> {
                if (error != null) {
                    LOGGER.warn("Could not optimize SculkProtect database after purge", error);
                }
                return deleted;
            });
        });
    }

    public CompletableFuture<Void> optimize() {
        if (!sqlite) {
            return CompletableFuture.completedFuture(null);
        }
        return submit(writerExecutor, false, true, tx -> {
            try (Statement statement = tx.connection.createStatement()) {
                statement.execute("PRAGMA wal_checkpoint(TRUNCATE)");
                statement.execute("VACUUM");
            }
            return null;
        });
    }

    public CompletableFuture<Void> playerJoined(GameProfile profile) {
        return submitWrite(tx -> {
            tx.player(profile, true);
            return null;
        });
    }

    public CompletableFuture<List<PlayerRecord>> players(Set<UUID> profiles) {
        Set<UUID> uuids = Set.copyOf(profiles);
        return submitRead(tx -> {
            Where where = new Where();
            if (!uuids.isEmpty()) {
                where.add("player_id IN (" + placeholders(uuids.size()) + ")",
                        uuids.stream().map(ActionDatabase::uuidBytes).toArray());
            }
            return tx.query("SELECT player_id, player_name, first_join, last_join FROM players" + where.sql(), rows -> {
                List<PlayerRecord> result = new ArrayList<>();
                while (rows.next()) {
                    result.add(new PlayerRecord(
                            new GameProfile(uuid(rows.getBytes(1)), rows.getString(2)),
                            instant(rows.getObject(3)), instant(rows.getObject(4))));
                }
                return List.copyOf(result);
            }, where.arguments.toArray());
        });
    }

    public CompletableFuture<Set<String>> knownSources() {
        return submitRead(tx -> {
            tx.load(Lookup.SOURCE);
            return tx.staged.get(Lookup.SOURCE).keySet().stream().map(String.class::cast)
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
        });
    }

    public CompletableFuture<List<GameProfile>> playersNamed(String name) {
        return submitRead(tx -> tx.query("SELECT player_id, player_name FROM players WHERE LOWER(player_name) = LOWER(?)",
                rows -> {
                    List<GameProfile> matches = new ArrayList<>();
                    while (rows.next()) {
                        matches.add(new GameProfile(uuid(rows.getBytes(1)), rows.getString(2)));
                    }
                    return List.copyOf(matches);
                }, name));
    }

    @Override
    public void close() {
        closed = true;
        writerExecutor.shutdownNow();
        readerExecutor.shutdownNow();
        for (CompletableFuture<?> request : pending) {
            request.cancel(false);
        }
        try {
            writerExecutor.awaitTermination(2, TimeUnit.SECONDS);
            readerExecutor.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        for (Connection connection : List.copyOf(openConnections)) {
            closeQuietly(connection);
        }
        openConnections.clear();
        if (source instanceof AutoCloseable closeable) {
            try {
                closeable.close();
            } catch (Exception error) {
                LOGGER.warn("Could not close the SculkProtect data source", error);
            }
        }
    }

    private Connection openConnection(boolean readOnly) throws SQLException {
        Connection connection = source.getConnection();
        if (sqlite) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
                statement.execute("PRAGMA busy_timeout = 5000");
                statement.execute("PRAGMA synchronous = NORMAL");
                statement.execute("PRAGMA cache_size = -16000");
                statement.execute("PRAGMA temp_store = MEMORY");
                if (readOnly) {
                    statement.execute("PRAGMA query_only = ON");
                }
            } catch (SQLException error) {
                connection.close();
                throw error;
            }
        }
        return connection;
    }

    private Connection borrowConnection(boolean readOnly) throws SQLException {
        if (!sqlite) {
            return openConnection(readOnly);
        }
        Connection existing = persistentConnection.get();
        if (existing != null && !existing.isClosed()) {
            return existing;
        }
        if (existing != null) {
            openConnections.remove(existing);
            persistentConnection.remove();
        }
        Connection created = openConnection(readOnly);
        persistentConnection.set(created);
        openConnections.add(created);
        return created;
    }

    private void discardPersistentConnection(Connection connection) {
        if (!sqlite || connection == null) {
            return;
        }
        if (persistentConnection.get() == connection) {
            persistentConnection.remove();
        }
        openConnections.remove(connection);
        closeQuietly(connection);
    }

    private void closeQuietly(Connection connection) {
        try {
            connection.close();
        } catch (SQLException error) {
            LOGGER.warn("Could not close the SculkProtect database connection", error);
        }
    }

    private <T> CompletableFuture<T> submitWrite(TransactionWork<T> work) {
        return submit(writerExecutor, false, false, work);
    }

    private <T> CompletableFuture<T> submitRead(TransactionWork<T> work) {
        return submit(readerExecutor, true, false, work);
    }

    private <T> CompletableFuture<T> submit(ExecutorService targetExecutor, boolean readOnly, boolean autoCommit,
                                            TransactionWork<T> work) {
        CompletableFuture<T> result = new CompletableFuture<>();
        pending.add(result);
        result.whenComplete((value, error) -> pending.remove(result));
        try {
            targetExecutor.execute(() -> {
                try {
                    if (!result.isDone()) {
                        result.complete(run(work, readOnly, autoCommit));
                    }
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    result.completeExceptionally(error);
                } catch (Exception error) {
                    result.completeExceptionally(error);
                }
            });
        } catch (RejectedExecutionException error) {
            result.completeExceptionally(error);
        }
        return result;
    }

    private <T> T run(TransactionWork<T> work, boolean readOnly, boolean autoCommit)
            throws SQLException, InterruptedException {
        for (int attempt = 1; ; attempt++) {
            awaitWritable(readOnly);
            try {
                return executeAttempt(work, readOnly, autoCommit);
            } catch (SQLException error) {
                if (attempt >= 10 || closed) {
                    throw error;
                }
            }
            Thread.sleep(Math.min(300_000, 1000L << (attempt - 1)));
        }
    }

    private void awaitWritable(boolean readOnly) throws InterruptedException {
        if (!readOnly) {
            while (!closed && !saveAllowed.getAsBoolean()) {
                Thread.sleep(1000);
            }
        }
        if (closed) {
            throw new InterruptedException("Database is closed");
        }
    }

    private <T> T executeAttempt(TransactionWork<T> work, boolean readOnly, boolean autoCommit) throws SQLException {
        Connection connection = null;
        try {
            connection = borrowConnection(readOnly);
            boolean transactional = !autoCommit && (!readOnly || !sqlite);
            connection.setAutoCommit(!transactional);
            Transaction tx = new Transaction(connection);
            T result = runInTransaction(connection, tx, work, transactional);
            tx.staged.forEach((key, rows) -> cache.get(key).putAll(rows));
            return result;
        } catch (SQLException error) {
            discardPersistentConnection(connection);
            throw error;
        } finally {
            if (!sqlite && connection != null) {
                closeQuietly(connection);
            }
        }
    }

    private static <T> T runInTransaction(Connection connection, Transaction tx, TransactionWork<T> work,
                                          boolean transactional) throws SQLException {
        try {
            T result = work.run(tx);
            if (transactional) {
                connection.commit();
            }
            return result;
        } catch (SQLException | RuntimeException error) {
            if (transactional) {
                rollbackQuietly(connection, error);
            }
            throw error;
        }
    }

    private static void rollbackQuietly(Connection connection, Throwable primary) {
        try {
            connection.rollback();
        } catch (SQLException rollbackError) {
            primary.addSuppressed(rollbackError);
        }
    }

    private final class Transaction {
        private final Connection connection;
        private final boolean log = logSql.getAsBoolean();
        private final Map<Lookup, Map<Object, Integer>> staged = new EnumMap<>(Lookup.class);

        private Transaction(Connection connection) {
            this.connection = connection;
        }

        private Map<Object, Integer> stage(Lookup lookup) {
            return staged.computeIfAbsent(lookup, key -> new HashMap<>());
        }

        private void load(Lookup lookup) throws SQLException {
            query("SELECT " + lookup.column + ", id FROM " + lookup.table, rows -> {
                while (rows.next()) {
                    Object key = lookup == Lookup.PLAYER ? uuid(rows.getBytes(1)) : rows.getString(1);
                    stage(lookup).put(key, rows.getInt(2));
                }
                return null;
            });
        }

        private Integer find(Lookup lookup, Object value) throws SQLException {
            Integer id = stage(lookup).get(value);
            if (id == null) {
                id = cache.get(lookup).get(value);
            }
            if (id != null) {
                return id;
            }
            Object stored = value instanceof UUID uuid ? uuidBytes(uuid) : value;
            id = query("SELECT id FROM " + lookup.table + " WHERE " + lookup.column + " = ?",
                    rows -> rows.next() ? rows.getInt(1) : null, stored);
            if (id != null) {
                stage(lookup).put(value, id);
            }
            return id;
        }

        private int store(Lookup lookup, String value) throws SQLException {
            Integer id = find(lookup, value);
            if (id == null) {
                id = insert("INSERT INTO " + lookup.table + " (" + lookup.column + ") VALUES (?)", value);
                stage(lookup).put(value, id);
            }
            return id;
        }

        private int player(GameProfile profile, boolean join) throws SQLException {
            UUID uuid = profile.getId();
            Integer id = find(Lookup.PLAYER, uuid);
            if (id == null || join) {
                Object now = encodeTime(Instant.now());
                if (id == null) {
                    id = insert("INSERT INTO players (player_id, player_name, first_join, last_join) VALUES (?, ?, ?, ?)",
                            uuidBytes(uuid), profile.getName(), now, now);
                    stage(Lookup.PLAYER).put(uuid, id);
                } else {
                    update("UPDATE players SET player_name = ?, last_join = ? WHERE id = ?", profile.getName(), now, id);
                }
            }
            return id;
        }

        private Where filter(SearchParams params) throws SQLException {
            Where where = new Where();
            BoundingBox box = params.bounds();
            if (box != null && !global(box)) {
                where.add("a.x BETWEEN ? AND ? AND a.y BETWEEN ? AND ? AND a.z BETWEEN ? AND ?",
                        box.minX(), box.maxX(), box.minY(), box.maxY(), box.minZ(), box.maxZ());
            }
            if (params.before() != null) {
                where.add("a.time <= ?", encodeTime(params.before()));
            }
            if (params.after() != null) {
                where.add("a.time >= ?", encodeTime(params.after()));
            }
            if (params.rolledBack() != null) {
                where.add("a.rolled_back = ?", params.rolledBack());
            }
            category(where, Lookup.SOURCE, params.sourceNames(), Function.identity());
            category(where, Lookup.ACTION, params.actions(), Function.identity());
            category(where, Lookup.WORLD, params.worlds(), ResourceLocation::toString);
            category(where, Lookup.OBJECT, params.objects(), ResourceLocation::toString);
            category(where, Lookup.PLAYER, params.sourcePlayerIds(), Function.identity());
            return where;
        }

        private <T> void category(Where where, Lookup lookup, Set<SearchParams.Filter<T>> entries,
                                  Function<T, ?> key) throws SQLException {
            if (entries == null || entries.isEmpty()) {
                return;
            }
            boolean hasAllowed = false;
            List<String> allowed = new ArrayList<>();
            List<Object> arguments = new ArrayList<>();
            for (SearchParams.Filter<T> entry : entries) {
                if (entry.allowed()) {
                    hasAllowed = true;
                }
                Integer id = find(lookup, key.apply(entry.value()));
                if (id == null) {
                    continue;
                }
                if (entry.allowed()) {
                    allowed.add(lookup == Lookup.OBJECT ? "(a.object_id = ? OR a.old_object_id = ?)"
                            : lookup.actionColumn + " = ?");
                    arguments.add(id);
                    if (lookup == Lookup.OBJECT) {
                        arguments.add(id);
                    }
                } else if (lookup == Lookup.OBJECT) {
                    where.add("a.object_id <> ? AND a.old_object_id <> ?", id, id);
                } else {
                    where.add("(" + lookup.actionColumn + " <> ? OR " + lookup.actionColumn + " IS NULL)", id);
                }
            }
            if (hasAllowed) {
                if (allowed.isEmpty()) {
                    where.add("1 = 0");
                } else {
                    where.add("(" + String.join(" OR ", allowed) + ")", arguments.toArray());
                }
            }
        }

        private long count(Where where) throws SQLException {
            return query("SELECT COUNT(*) FROM actions a" + where.sql(), rows -> {
                rows.next();
                return rows.getLong(1);
            }, where.arguments.toArray());
        }

        private List<ActionRecord> selectReversal(SearchParams params, boolean restore, Set<Integer> ids)
                throws SQLException {
            if (!ids.isEmpty()) {
                List<Integer> sorted = ids.stream()
                        .sorted(restore ? Comparator.naturalOrder() : Comparator.reverseOrder()).toList();
                List<ActionRecord> records = new ArrayList<>();
                for (int start = 0; start < sorted.size(); start += 500) {
                    List<Integer> batch = sorted.subList(start, Math.min(start + 500, sorted.size()));
                    Where where = new Where();
                    where.add("a.id IN (" + placeholders(batch.size()) + ")", batch.toArray());
                    where.add("a.rolled_back = ?", restore);
                    records.addAll(actions(where, restore ? " ORDER BY a.id ASC" : " ORDER BY a.id DESC"));
                }
                return List.copyOf(records);
            }
            Where where = filter(params);
            where.add("a.rolled_back = ?", restore);
            return actions(where, restore ? " ORDER BY a.id ASC" : " ORDER BY a.id DESC");
        }

        private List<ActionRecord> actions(Where where, String suffix, Object... moreArgs) throws SQLException {
            List<Object> args = new ArrayList<>(where.arguments);
            java.util.Collections.addAll(args, moreArgs);
            return query(SELECT_ACTIONS + where.sql() + suffix, this::readActions, args.toArray());
        }

        private List<ActionRecord> readActions(ResultSet rows) throws SQLException {
            List<ActionRecord> records = new ArrayList<>();
            while (rows.next()) {
                String identifier = rows.getString("action_type");
                if (!registeredType.test(identifier)) {
                    LOGGER.warn("Unknown action type {}", identifier);
                    continue;
                }
                byte[] player = rows.getBytes("player_uuid");
                GameProfile profile = player == null ? null : new GameProfile(uuid(player), rows.getString("player_name"));
                records.add(new ActionRecord(
                        rows.getInt("id"), identifier, instant(rows.getObject("time")),
                        new BlockPos(rows.getInt("x"), rows.getInt("y"), rows.getInt("z")),
//? if <1.21 {
                        new ResourceLocation(rows.getString("dimension")),
                        new ResourceLocation(rows.getString("current_object")),
                        new ResourceLocation(rows.getString("old_object")),
//?} else {
/*
                        ResourceLocation.parse(rows.getString("dimension")),
                        ResourceLocation.parse(rows.getString("current_object")),
                        ResourceLocation.parse(rows.getString("old_object")),
*/
//?}
                        rows.getString("block_state"), rows.getString("old_block_state"), rows.getString("source_name"),
                        profile, rows.getString("extra_data"), rows.getBoolean("rolled_back")));
            }
            return List.copyOf(records);
        }

        private void setRolledBack(List<Integer> ids, boolean value) throws SQLException {
            for (int start = 0; start < ids.size(); start += 500) {
                List<Integer> batch = ids.subList(start, Math.min(start + 500, ids.size()));
                List<Object> args = new ArrayList<>(batch.size() + 1);
                args.add(value);
                args.addAll(batch);
                update("UPDATE actions SET rolled_back = ? WHERE id IN (" + placeholders(batch.size()) + ")", args.toArray());
            }
        }

        private <T> T query(String sql, ReadRows<T> reader, Object... args) throws SQLException {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                bind(statement, sql, args);
                try (ResultSet rows = statement.executeQuery()) {
                    return reader.read(rows);
                }
            }
        }

        private int update(String sql, Object... args) throws SQLException {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                bind(statement, sql, args);
                return statement.executeUpdate();
            }
        }

        private int insert(String sql, Object... args) throws SQLException {
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                bind(statement, sql, args);
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Database did not return an ID for an inserted row");
                    }
                    return keys.getInt(1);
                }
            }
        }

        private void bind(PreparedStatement statement, String sql, Object... args) throws SQLException {
            for (int i = 0; i < args.length; i++) {
                statement.setObject(i + 1, args[i]);
            }
            if (log) {
                LOGGER.info("SQL: {} {}", sql.strip(), java.util.Arrays.deepToString(args));
            }
        }
    }

    private static String placeholders(int size) {
        return String.join(", ", java.util.Collections.nCopies(size, "?"));
    }

    private static boolean global(BoundingBox box) {
        return box.minX() == -Integer.MAX_VALUE && box.minY() == -Integer.MAX_VALUE && box.minZ() == -Integer.MAX_VALUE
                && box.maxX() == Integer.MAX_VALUE && box.maxY() == Integer.MAX_VALUE && box.maxZ() == Integer.MAX_VALUE;
    }

    private Object encodeTime(Instant instant) {
        return integerTimestamps ? instant.toEpochMilli() : TIME.format(instant);
    }

    private static Instant instant(Object raw) {
        if (raw instanceof Number number) {
            return Instant.ofEpochMilli(number.longValue());
        }
        String text = String.valueOf(raw);
        try {
            return Instant.ofEpochMilli(Long.parseLong(text));
        } catch (NumberFormatException notEpoch) {
            return LocalDateTime.parse(text, STORED_TIME).toInstant(ZoneOffset.UTC);
        }
    }

    private static byte[] uuidBytes(UUID uuid) {
        return ByteBuffer.allocate(16).putLong(uuid.getMostSignificantBits()).putLong(uuid.getLeastSignificantBits()).array();
    }

    private static UUID uuid(byte[] bytes) {
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        return new UUID(buffer.getLong(), buffer.getLong());
    }

    private enum Lookup {
        ACTION(Schema.ACTION_TYPES, "action_identifier", "a.action_id"),
        OBJECT(Schema.OBJECTS, "identifier", "a.object_id"),
        WORLD("worlds", "identifier", "a.world_id"),
        SOURCE("sources", "name", "a.source"),
        PLAYER("players", "player_id", "a.player_id");

        private final String table;
        private final String column;
        private final String actionColumn;

        Lookup(String table, String column, String actionColumn) {
            this.table = table;
            this.column = column;
            this.actionColumn = actionColumn;
        }
    }

    private static final class Where {
        private final List<String> clauses = new ArrayList<>();
        private final List<Object> arguments = new ArrayList<>();

        private void add(String condition, Object... values) {
            clauses.add(condition);
            java.util.Collections.addAll(arguments, values);
        }

        private String sql() {
            return clauses.isEmpty() ? "" : " WHERE " + String.join(" AND ", clauses);
        }
    }

    @FunctionalInterface
    private interface TransactionWork<T> {
        T run(Transaction tx) throws SQLException;
    }

    @FunctionalInterface
    private interface ReadRows<T> {
        T read(ResultSet rows) throws SQLException;
    }

    public record PlayerRecord(GameProfile profile, Instant firstJoin, Instant lastJoin) {
    }
}
