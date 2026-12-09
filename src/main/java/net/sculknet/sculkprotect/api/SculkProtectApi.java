package net.sculknet.sculkprotect.api;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** The public SculkProtect API. Get the instance from {@code SculkProtect.getApi()}. */
public interface SculkProtectApi {
    ExtensionManager extensions();

    /**
     * Reads a value from the system property, environment variable, local configuration, or spec default, in that order.
     *
     * @throws IllegalArgumentException if the configured value does not match the spec type
     */
    <T> T configValue(ConfigSpec<T> spec);

    CompletableFuture<SearchResult> searchActions(SearchParams params, int page);

    CompletableFuture<Long> countActions(SearchParams params);

    CompletableFuture<List<ActionRecord>> rollbackActions(SearchParams params);

    CompletableFuture<List<ActionRecord>> restoreActions(SearchParams params);

    void logAction(ActionRecord action);

    void registerActionType(Supplier<? extends ActionType> factory);
}
