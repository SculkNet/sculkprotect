package net.sculknet.sculkprotect.core;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.sculknet.sculkprotect.api.ActionRecord;
import net.sculknet.sculkprotect.api.ActionType;
import net.sculknet.sculkprotect.api.SearchParams;
import net.sculknet.sculkprotect.database.ActionDatabase;
import net.sculknet.sculkprotect.hook.HookContext;
import net.sculknet.sculkprotect.message.Messages;
import org.slf4j.Logger;

/**
 * Runs rollbacks and restores one at a time. A database reader selects the rows, the server end tick changes
 * the world, and the database writer then flags the changed rows. The next request starts after that commit.
 */
public final class ReversalService {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int REVERSAL_BATCH_LIMIT = 256;
    private static final long REVERSAL_TICK_BUDGET_NANOS = 15_000_000L;
    private static final long SHUTDOWN_WRITE_TIMEOUT_SECONDS = 5;
    private final SculkProtectRuntime runtime;
    private final Messages messages;
    private final Object lock = new Object();
    // The fields below are guarded by lock.
    private final Set<PendingReversal> unfinished = new LinkedHashSet<>();
    private CompletableFuture<?> reversalTail = CompletableFuture.completedFuture(null);
    private PendingReversal activeReversal;
    private Session session;
    // Server thread only. Holds applied changes whose flags could not be written while saving was off.
    private PendingReversal retained;

    ReversalService(SculkProtectRuntime runtime, Messages messages) {
        this.runtime = runtime;
        this.messages = messages;
    }

    /**
     * Queues a rollback or restore. This method is safe to call from any thread. The result contains the
     * records that changed the world, in application order. Chat feedback needs a source and announce.
     */
    public CompletableFuture<List<ActionRecord>> reverse(CommandSourceStack source, SearchParams params,
                                                         boolean restore, boolean announce) {
        return reverse(source, params, restore, announce, Set.of());
    }

    public CompletableFuture<List<ActionRecord>> reverse(CommandSourceStack source, SearchParams params,
                                                         boolean restore, boolean announce, Set<Integer> ids) {
        Objects.requireNonNull(params);
        boolean feedback = source != null && announce;
        CompletableFuture<List<ActionRecord>> result = admit(source, params, restore, feedback, Set.copyOf(ids));
        if (feedback) {
            reportFailure(source, result);
        }
        return result;
    }

    void open() {
        synchronized (lock) {
            session = new Session(runtime.server(), runtime.database());
        }
    }

    void tick() {
        PendingReversal job;
        synchronized (lock) {
            job = activeReversal;
        }
        if (job == null || job.flagWrite != null) {
            return;
        }
        if (job.index == 0 && !begin(job)) {
            return;
        }
        applyBatch(job);
        if (job.index >= job.records.size()) {
            finish(job);
        }
    }

    /** Stops admission and application. Call on the server thread, before the world save. */
    void close() {
        PendingReversal job;
        List<PendingReversal> remaining;
        synchronized (lock) {
            session = null;
            job = activeReversal;
            activeReversal = null;
            reversalTail = CompletableFuture.completedFuture(null);
            remaining = new ArrayList<>(unfinished);
        }
        if (job != null) {
            closeActive(job);
        }
        // A retained job that was fully applied gets its result from finishStop.
        if (retained != null && retained.fullyAttempted()) {
            remaining.remove(retained);
        }
        remaining.forEach(ReversalService::failStopped);
    }

    /** Writes retained flags. Call on the server thread, after the world save and before the database closes. */
    void finishStop() {
        PendingReversal job = retained;
        retained = null;
        synchronized (lock) {
            unfinished.clear();
        }
        if (job == null) {
            return;
        }
        if (job.flagWrite == null && runtime.saveAllowed()) {
            job.flagWrite = writeFlags(job);
        }
        if (canConfirm(job)) {
            saveFlags(job);
        } else {
            warnUnconfirmed(job, null);
        }
        failStopped(job);
    }

    private CompletableFuture<List<ActionRecord>> admit(CommandSourceStack source, SearchParams params,
                                                        boolean restore, boolean feedback, Set<Integer> ids) {
        PendingReversal job;
        CompletableFuture<?> previous;
        synchronized (lock) {
            if (session == null) {
                return CompletableFuture.failedFuture(new IllegalStateException("The SculkProtect database is not open"));
            }
            job = new PendingReversal(session, source, params, restore, feedback, ids);
            previous = reversalTail;
            reversalTail = job.result;
            unfinished.add(job);
        }
        job.result.whenComplete((records, error) -> forget(job));
        CompletableFuture<List<ActionRecord>> published = publish(job.result);
        previous.whenComplete((ignored, error) -> select(job));
        return published;
    }

    // The caller gets a separate future, so cancellation does not advance the queue. Completion moves to the
    // common pool, so caller continuations do not run on the database writer or the server thread.
    private static <T> CompletableFuture<T> publish(CompletableFuture<T> internal) {
        CompletableFuture<T> published = new CompletableFuture<>();
        internal.whenCompleteAsync((value, error) -> {
            if (error != null) {
                published.completeExceptionally(error);
            } else {
                published.complete(value);
            }
        }, ForkJoinPool.commonPool());
        return published;
    }

    private void forget(PendingReversal job) {
        synchronized (lock) {
            unfinished.remove(job);
            if (activeReversal == job) {
                activeReversal = null;
            }
        }
    }

    private void select(PendingReversal job) {
        synchronized (lock) {
            if (job.session != session) {
                return;
            }
        }
        job.session.database().selectReversal(job.params, job.restore, job.ids).whenComplete((records, error) -> {
            if (error != null) {
                job.result.completeExceptionally(error);
                return;
            }
            synchronized (lock) {
                if (job.session == session) {
                    job.records = records;
                    activeReversal = job;
                }
            }
        });
    }

    private boolean begin(PendingReversal job) {
        if (job.records.isEmpty()) {
            if (job.feedback) {
                job.source.sendFailure(messages.text(job.source, "error.sculkprotect.command.no_results"));
            }
            job.result.complete(List.of());
            return false;
        }
        announce(job, "start", job.records.size());
        return true;
    }

    private void applyBatch(PendingReversal job) {
        long deadline = System.nanoTime() + REVERSAL_TICK_BUDGET_NANOS;
        int processed = 0;
        while (job.index < job.records.size() && processed < REVERSAL_BATCH_LIMIT) {
            ActionRecord record = job.records.get(job.index++);
            if (apply(job, record)) {
                job.applied.add(record);
            } else {
                job.failed.merge(record.identifier(), 1, Integer::sum);
            }
            processed++;
            if (System.nanoTime() >= deadline) {
                break;
            }
        }
    }

    private boolean apply(PendingReversal job, ActionRecord record) {
        try {
            return HookContext.withoutCapture(() -> change(job, record));
        } catch (RuntimeException error) {
            LOGGER.warn("Could not reverse action {} of type {}", record.id(), record.identifier(), error);
            return false;
        }
    }

    private boolean change(PendingReversal job, ActionRecord record) {
        ActionType action = runtime.actions().get(record.identifier());
        if (action == null) {
            LOGGER.warn("Could not reverse action {}: unknown type {}", record.id(), record.identifier());
            return false;
        }
        MinecraftServer server = job.session.server();
        boolean success = job.restore ? action.restore(record, server) : action.rollback(record, server);
        if (!success) {
            job.skipped.merge(record.identifier(), 1, Integer::sum);
        }
        return success;
    }

    private static void logSkipped(PendingReversal job) {
        if (job.skipped.isEmpty()) {
            return;
        }
        int total = job.skipped.values().stream().mapToInt(Integer::intValue).sum();
        String types = job.skipped.entrySet().stream()
                .map(entry -> "type=" + entry.getKey() + " x" + entry.getValue())
                .collect(Collectors.joining(", "));
        LOGGER.info("Reversal skipped {} records: {}", total, types);
    }

    private void finish(PendingReversal job) {
        logSkipped(job);
        job.failed.forEach((type, count) -> announce(job, "fail", type, count));
        if (job.applied.isEmpty()) {
            announce(job, "finish", job.records.size());
            job.result.complete(List.of());
            return;
        }
        job.flagWrite = writeFlags(job);
        job.flagWrite.whenComplete((ignored, error) -> {
            if (error == null) {
                completeSuccess(job);
            } else if (fail(job, error)) {
                warnUnconfirmed(job, error);
            }
        });
    }

    private void completeSuccess(PendingReversal job) {
        if (job.result.complete(job.appliedRecords())) {
            job.session.server().execute(() -> announce(job, "finish", job.records.size()));
        }
    }

    private static CompletableFuture<Void> writeFlags(PendingReversal job) {
        return job.session.database().setRolledBack(job.appliedIds(), !job.restore);
    }

    private void closeActive(PendingReversal job) {
        if (!job.fullyAttempted()) {
            logSkipped(job);
        }
        if (job.applied.isEmpty()) {
            return;
        }
        if (job.flagWrite == null && runtime.saveAllowed()) {
            job.flagWrite = writeFlags(job);
        }
        if (canConfirm(job)) {
            saveFlags(job);
        } else {
            retained = job;
        }
    }

    // The database writer holds writes while saving is off, so a pending write cannot finish then.
    private boolean canConfirm(PendingReversal job) {
        return job.flagWrite != null && (job.flagWrite.isDone() || runtime.saveAllowed());
    }

    // The database close cancels pending writes, so the flags for applied changes must commit before it.
    private void saveFlags(PendingReversal job) {
        if (await(job, job.flagWrite) && job.fullyAttempted()) {
            completeSuccess(job);
        }
    }

    private static void failStopped(PendingReversal job) {
        fail(job, new IllegalStateException("The server stopped before the reversal finished"));
    }

    private static boolean fail(PendingReversal job, Throwable error) {
        return job.result.completeExceptionally(error);
    }

    private static boolean await(PendingReversal job, CompletableFuture<Void> write) {
        try {
            write.get(SHUTDOWN_WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            return true;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            warnUnconfirmed(job, interrupted);
        } catch (ExecutionException | TimeoutException | CancellationException error) {
            warnUnconfirmed(job, error);
        }
        return false;
    }

    private static void warnUnconfirmed(PendingReversal job, Throwable error) {
        LOGGER.warn("The world changed, but the database did not confirm rolled_back={} for actions {}",
                !job.restore, job.appliedIds(), error);
    }

    private void announce(PendingReversal job, String stage, Object... args) {
        if (!job.feedback) {
            return;
        }
        String key = (job.restore ? "text.sculkprotect.restore." : "text.sculkprotect.rollback.") + stage;
        job.source.sendSuccess(() -> messages.text(job.source, key, args), true);
    }

    private static void reportFailure(CommandSourceStack source, CompletableFuture<?> result) {
        result.whenComplete((value, error) -> {
            if (error != null) {
                LOGGER.warn("SculkProtect command failed", error);
                source.getServer().execute(() -> source.sendFailure(
                        Component.literal("SculkProtect could not finish this request. Check the server log.")));
            }
        });
    }

    private record Session(MinecraftServer server, ActionDatabase database) {
    }

    private static final class PendingReversal {
        final Session session;
        final CommandSourceStack source;
        final SearchParams params;
        final boolean restore;
        final boolean feedback;
        final Set<Integer> ids;
        final CompletableFuture<List<ActionRecord>> result = new CompletableFuture<>();
        final List<ActionRecord> applied = new ArrayList<>();
        final Map<String, Integer> failed = new HashMap<>();
        final Map<String, Integer> skipped = new TreeMap<>();
        List<ActionRecord> records;
        CompletableFuture<Void> flagWrite;
        int index;

        PendingReversal(Session session, CommandSourceStack source, SearchParams params,
                        boolean restore, boolean feedback, Set<Integer> ids) {
            this.session = session;
            this.source = source;
            this.params = params;
            this.restore = restore;
            this.feedback = feedback;
            this.ids = ids;
        }

        boolean fullyAttempted() {
            return records != null && index >= records.size();
        }

        List<Integer> appliedIds() {
            return applied.stream().map(ActionRecord::id).toList();
        }

        List<ActionRecord> appliedRecords() {
            return applied.stream().map(record -> record.withRolledBack(!restore)).toList();
        }
    }
}
