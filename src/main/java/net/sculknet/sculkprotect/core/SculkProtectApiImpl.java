package net.sculknet.sculkprotect.core;

import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.sculknet.sculkprotect.api.ActionRecord;
import net.sculknet.sculkprotect.api.ActionType;
import net.sculknet.sculkprotect.api.ConfigSpec;
import net.sculknet.sculkprotect.api.ExtensionManager;
import net.sculknet.sculkprotect.api.SculkProtectApi;
import net.sculknet.sculkprotect.api.SearchParams;
import net.sculknet.sculkprotect.api.SearchResult;
import net.sculknet.sculkprotect.command.QueryParser;
import net.sculknet.sculkprotect.database.ActionDatabase;
import net.sculknet.sculkprotect.hook.HookContext;
import org.slf4j.Logger;

final class SculkProtectApiImpl implements SculkProtectApi {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final SculkProtectRuntime runtime;
    private final ExtensionManager extensions;

    SculkProtectApiImpl(SculkProtectRuntime runtime, ExtensionManager extensions) {
        this.runtime = Objects.requireNonNull(runtime);
        this.extensions = Objects.requireNonNull(extensions);
    }

    @Override
    public ExtensionManager extensions() {
        return extensions;
    }

    @Override
    public <T> T configValue(ConfigSpec<T> spec) {
        ConfigSpec<T> winner = ((ExtensionManagerImpl) extensions).winningSpec(spec);
        return runtime.config().extensionValue(winner);
    }

    @Override
    public CompletableFuture<SearchResult> searchActions(SearchParams params, int page) {
        Objects.requireNonNull(params);
        ActionDatabase database = runtime.database();
        if (database == null) {
            return closedDatabase();
        }
        return database.search(params, page, runtime.config().values().search().pageSize());
    }

    @Override
    public CompletableFuture<Long> countActions(SearchParams params) {
        Objects.requireNonNull(params);
        ActionDatabase database = runtime.database();
        if (database == null) {
            return closedDatabase();
        }
        return database.count(params);
    }

    @Override
    public CompletableFuture<List<ActionRecord>> rollbackActions(SearchParams params) {
        return reversal(params, false);
    }

    @Override
    public CompletableFuture<List<ActionRecord>> restoreActions(SearchParams params) {
        return reversal(params, true);
    }

    @Override
    public void logAction(ActionRecord action) {
        Objects.requireNonNull(action);
        if (!runtime.actions().contains(action.identifier())) {
            throw new IllegalArgumentException("Action type is not registered: " + action.identifier());
        }
        if (HookContext.suppressed()) {
            return;
        }
        var queue = runtime.queue();
        if (queue == null) {
            LOGGER.warn("Could not log action {} because the action queue is not open", action.identifier());
            return;
        }
        queue.enqueue(action);
    }

    @Override
    public void registerActionType(Supplier<? extends ActionType> factory) {
        runtime.actions().register(factory);
    }

    private CompletableFuture<List<ActionRecord>> reversal(SearchParams params, boolean restore) {
        Objects.requireNonNull(params);
        String error = QueryParser.specificityError(params, runtime.config().values().search().maxRange());
        if (error != null) {
            return CompletableFuture.failedFuture(new IllegalArgumentException(error));
        }
        return runtime.reversals().reverse(null, params, restore, false);
    }

    private static <T> CompletableFuture<T> closedDatabase() {
        return CompletableFuture.failedFuture(new IllegalStateException("The SculkProtect database is not open"));
    }
}
