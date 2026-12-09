package net.sculknet.sculkprotect.api;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import net.sculknet.sculkprotect.action.ActionRecord;
import net.sculknet.sculkprotect.action.ActionType;
import net.sculknet.sculkprotect.core.SculkProtectRuntime;
import net.sculknet.sculkprotect.database.ActionDatabase;

public final class SculkProtectApi {
    private final SculkProtectRuntime runtime;
    private final ExtensionManager extensions = new ExtensionManager();

    public SculkProtectApi(SculkProtectRuntime runtime) {
        this.runtime = Objects.requireNonNull(runtime);
    }

    public ExtensionManager extensions() {
        return extensions;
    }

    public ExtensionManager getExtensionManager() {
        return extensions;
    }

    public void registerExtension(SculkProtectExtension extension) {
        extensions.registerExtension(extension);
    }

    public Object configValue(ConfigSpec spec) {
        Object value = runtime.config().extensionValue(spec.key());
        return value == null ? spec.defaultValue() : value;
    }

    public CompletableFuture<SearchResult> searchActions(SearchParams params, int page) {
        return database().search(Objects.requireNonNull(params), page, runtime.config().values().search().pageSize());
    }

    public CompletableFuture<Long> countActions(SearchParams params) {
        return database().count(Objects.requireNonNull(params));
    }

    public CompletableFuture<List<ActionRecord>> rollbackActions(SearchParams params) {
        return reversal(params, false);
    }

    public CompletableFuture<List<ActionRecord>> restoreActions(SearchParams params) {
        return reversal(params, true);
    }

    public void logAction(ActionRecord action) {
        Objects.requireNonNull(action);
        if (action.identifier().length() > 16) {
            throw new IllegalArgumentException("Action identifiers must not exceed 16 characters");
        }
        var queue = runtime.queue();
        if (queue != null) queue.enqueue(action);
    }

    public void registerActionType(java.util.function.Supplier<? extends ActionType> factory) {
        runtime.actions().register(factory);
    }

    private CompletableFuture<List<ActionRecord>> reversal(SearchParams params, boolean restore) {
        Objects.requireNonNull(params);
        String error = params.specificityError(runtime.config().values().search().maxRange());
        if (error != null) {
            return CompletableFuture.failedFuture(new IllegalArgumentException(error));
        }
        return database().flagReversal(params, restore);
    }

    private ActionDatabase database() {
        ActionDatabase database = runtime.database();
        if (database == null) {
            throw new IllegalStateException("The SculkProtect database is not open");
        }
        return database;
    }
}
