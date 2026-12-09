# SculkProtect Extensions

## Purpose

An extension is a separate Fabric mod that uses the SculkProtect API. An extension can register custom action types, log actions, read its own config values, add subcommands under `/sculkprotect`, listen for logged actions, run searches and reversals, and supply a database provider. The extension runs on the server.

## Registration

Declare the entrypoint and the dependency in the extension mod's own `fabric.mod.json`:

```json
{
  "entrypoints": {
    "sculkprotect": ["example.ExampleExtension"]
  },
  "depends": {
    "sculkprotect": "*"
  }
}
```

The entrypoint class implements `SculkProtectExtension`, or one or more of its subtypes:

- `CommandExtension` if the class adds subcommands.
- `DatabaseExtension` if the class supplies a database.

A class that only logs actions or listens for events implements `SculkProtectExtension` only.

## Example extension

This class registers an action type, logs a record, reads a config value, adds a subcommand, and listens for logged actions.

```java
package example;

import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.sculknet.sculkprotect.SculkProtect;
import net.sculknet.sculkprotect.api.ActionEvents;
import net.sculknet.sculkprotect.api.ActionRecord;
import net.sculknet.sculkprotect.api.ActionType;
import net.sculknet.sculkprotect.api.CommandExtension;
import net.sculknet.sculkprotect.api.ConfigSpec;
import net.sculknet.sculkprotect.api.SculkProtectApi;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public final class ExampleExtension implements CommandExtension {
    private static final ConfigSpec<Boolean> ENABLED = ConfigSpec.bool("extensions.example.enabled", true);
    private static final AtomicLong MARKS_COMMITTED = new AtomicLong();

    private volatile SculkProtectApi api;

    public ExampleExtension() {
        // Register the action type and listener once per extension instance.
        SculkProtect.getApi().registerActionType(MarkAction::new);
        ActionEvents.ACTION_LOGGED.register(record -> {
            // Runs on the queue writer thread. The counter is thread-safe.
            if ("example-mark".equals(record.identifier())) {
                MARKS_COMMITTED.incrementAndGet();
            }
        });
    }

    /** Returns the number of example marks that the database has committed. */
    public static long committedMarkCount() {
        return MARKS_COMMITTED.get();
    }

    @Override
    public ResourceLocation getResourceLocation() {
        return new ResourceLocation("example", "example_extension");
    }

    @Override
    public List<ConfigSpec<?>> getConfigSpecs() {
        return List.of(ENABLED);
    }

    @Override
    public void onDatabaseOpen(SculkProtectApi api) {
        this.api = api;
    }

    @Override
    public void onDatabaseClose() {
        this.api = null;
    }

    @Override
    public List<CommandBuilder> registerSubcommands(CommandBuildContext context) {
        return List.of(() -> Commands.literal("example")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("item", ItemArgument.item(context))
                        .executes(ctx -> {
                            SculkProtectApi current = api;
                            if (current == null) {
                                ctx.getSource().sendFailure(Component.literal("The database is not open."));
                                return 0;
                            }
                            if (!current.configValue(ENABLED)) {
                                ctx.getSource().sendFailure(Component.literal("The example extension is disabled."));
                                return 0;
                            }
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            current.logAction(ActionRecord.builder("example-mark")
                                    .position(player.blockPosition())
                                    .world(player.level().dimension().location())
                                    .build());
                            ctx.getSource().sendSuccess(() -> Component.literal("Example mark submitted."), false);
                            return 1;
                        }))
                .build());
    }

    /** A custom action type. It only records data and does not change the world. */
    private static final class MarkAction implements ActionType {
        @Override
        public String identifier() {
            return "example-mark";
        }

        @Override
        public ActionRecord createRecord() {
            return ActionRecord.builder(identifier()).build();
        }

        @Override
        public boolean rollback(ActionRecord action, MinecraftServer server) {
            return false;
        }

        @Override
        public boolean restore(ActionRecord action, MinecraftServer server) {
            return false;
        }

        @Override
        public void preview(ActionRecord action, ServerPlayer player, boolean restore, PreviewSink sink) {
            // No preview output for this action type.
        }
    }
}
```

Notes on the example:

- `logAction` validates the record and queues it. It throws `IllegalArgumentException` if the action type is not registered. The queue can drop the record when a blacklist entry matches. The writer thread writes queued records later. The only confirmation that a record was committed is the `ACTION_LOGGED` event.
- `identifier()` returns a stable ID. Use 1 to 16 characters. Do not change it after records exist, because stored records use it.
- `rollback` and `restore` return `false` by default. Return `true` only when the method changes the world and the change succeeds.
- Use `ItemArgument.item(context)` with the `CommandBuildContext` passed to `registerSubcommands`. Registry-backed arguments need this context.

## Database provider example

A database provider supplies the `DataSource` that stores action history. The provider receives `path`. This is the configured database directory, or the world root when no directory is set.

```java
package example;

import net.minecraft.resources.ResourceLocation;
import net.sculknet.sculkprotect.api.DatabaseExtension;
import org.sqlite.SQLiteDataSource;

import javax.sql.DataSource;
import java.nio.file.Path;

public final class ExampleDatabaseExtension implements DatabaseExtension {
    @Override
    public ResourceLocation getResourceLocation() {
        return new ResourceLocation("example", "example_database");
    }

    @Override
    public DataSource getDataSource(Path path) {
        // SQLite stores the data in one file under path. The driver creates the file on first use.
        SQLiteDataSource source = new SQLiteDataSource();
        source.setUrl("jdbc:sqlite:" + path.resolve("example.db"));
        return source;
    }
}
```

SculkProtect bundles the SQLite JDBC driver (`org.xerial:sqlite-jdbc`). To compile against `org.sqlite.SQLiteDataSource`, add the same version as a compile-only dependency in the extension's build script, and do not bundle a second copy. The example does not create the directory at `path`. If the directory may be missing, create it before you open the database.

If more than one provider is present, the first provider wins. The server log names the selected extension and each skipped extension.

## Configuration

### ConfigSpec

```java
public record ConfigSpec<T>(String key, Class<T> type, T defaultValue)
```

- `key` is one or more dot-separated names. Each name uses letters, digits, `_`, or `-`.
- `type` must be `String`, `Integer`, or `Boolean`.
- `defaultValue` must match `type`. A `null` default means the value is optional.

Helper methods:

```java
ConfigSpec.string("extensions.example.label", "default");
ConfigSpec.integer("extensions.example.limit", 10);
ConfigSpec.bool("extensions.example.enabled", true);
```

### Precedence

A value resolves in this order. The first source that has a value wins.

1. System property with the key name.
2. Environment variable. Use uppercase, and change dots to underscores. For example, `EXTENSIONS_EXAMPLE_ENABLED`.
3. `config/sculkprotect.toml`.
4. The default in the spec.

### File behavior

- A key with a dotted table path gets its missing table appended to the file at startup. Only specs with a non-null default are written. A spec with a `null` default is optional and is never written.
- A root key (no dot) can be read. The mod never writes it.
- A missing key inside a table that already exists is not written. Add the key by hand.
- A string default that the TOML reader (toml4j 0.7.2) cannot read back unchanged stays in memory only.
- If two specs use the same key, the first registered spec wins.

### Reading a value

```java
boolean enabled = SculkProtect.getApi().configValue(ENABLED);
```

`configValue` throws `IllegalArgumentException` when the configured value does not match the spec type.

## API operations and threading

The `SculkProtectApi` interface provides these operations. Get the instance with `SculkProtect.getApi()`.

| Method | Result |
| --- | --- |
| `CompletableFuture<SearchResult> searchActions(SearchParams params, int page)` | One page of matching records. |
| `CompletableFuture<Long> countActions(SearchParams params)` | Number of matching records. |
| `CompletableFuture<List<ActionRecord>> rollbackActions(SearchParams params)` | Applies matching records in reverse. Returns the records that were applied. |
| `CompletableFuture<List<ActionRecord>> restoreActions(SearchParams params)` | Re-applies matching records. Returns the records that were applied. |
| `void logAction(ActionRecord action)` | Validates the record and queues it for writing. Returns before the write. |
| `void registerActionType(Supplier<? extends ActionType> factory)` | Registers a custom action type. |

Rules:

- When the database is closed, the four future-returning methods return failed futures. They do not throw.
- Reversals (`rollbackActions` and `restoreActions`) need bounds and a source or time filter. Without them, the future fails.
- Reads and flag writes run on database executors.
- World changes run on the server tick. The server applies up to 256 records per tick. It checks a 15 ms budget between records.
- Do not block on these futures on the server thread.
- Search page numbers start at 1.
- To use a result on the server thread, pass the server as the executor:

  ```java
  api.searchActions(params, 1).thenAcceptAsync(result -> {
      // Runs on the server thread. Safe to use world and player state here.
  }, server);
  ```

  `MinecraftServer` implements `Executor`. Without the second argument, `thenAcceptAsync` runs the callback on the common ForkJoinPool. That thread is not the server thread. Passing `server` queues the callback on the server thread, where world access is safe.

### Lifecycle hooks

- `onDatabaseOpen(SculkProtectApi api)` runs on the server thread. It runs after the database is ready and before worlds load.
- `onDatabaseClose()` runs on the server thread. It runs after the database shuts down.

## ACTION_LOGGED

```java
ActionEvents.ACTION_LOGGED.register(record -> { ... });
```

The listener interface is `ActionEvents.ActionLogged`, with the method `void onActionLogged(ActionRecord record)`.

- The listener runs on the queue writer thread after a confirmed commit.
- The event fires for each record that the queue writer confirms as committed. This includes records from SculkProtect's built-in capture, not only records that extensions submit with `logAction`. Check `record.identifier()` to filter by type. During shutdown, a batch in flight can commit after the writer is interrupted, and that batch emits no event.
- Records that the blacklist drops before queueing do not trigger the listener.
- The record is the object that was queued. Its ID is usually -1.
- Keep listeners short. Schedule game work on the server thread.
- A listener that throws is logged. Other listeners still run.

## Known limits

- A reversal result holds only the records that were applied and committed.
- A failure or server stop can leave partial world changes.
- Cancelling the returned future does not stop the job.
- A purge that runs at the same time as a reversal can delete history after the reversal selects it.

## Migration

Extensions must be rebuilt against this version.

- `SculkProtectApi` is now an interface. Get the instance with `SculkProtect.getApi()`.
- `ActionRecord` and `ActionType` moved to `net.sculknet.sculkprotect.api`. Update the imports.
