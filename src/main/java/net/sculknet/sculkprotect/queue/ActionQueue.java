package net.sculknet.sculkprotect.queue;

import com.mojang.logging.LogUtils;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.sculknet.sculkprotect.api.ActionRecord;
import net.sculknet.sculkprotect.api.ActionEvents;
import net.sculknet.sculkprotect.config.SculkProtectConfig;
import net.sculknet.sculkprotect.database.ActionDatabase;
import org.slf4j.Logger;

public final class ActionQueue {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final SculkProtectConfig config;
    private final ActionDatabase database;
    private final ArrayDeque<ActionRecord> actions = new ArrayDeque<>();
    private final Object lock = new Object();
    private boolean stopping;
    private Thread writer;

    public ActionQueue(SculkProtectConfig config, ActionDatabase database) {
        this.config = config;
        this.database = database;
    }

    public boolean enqueue(ActionRecord action) {
        SculkProtectConfig.Actions blacklist = config.values().actions();
        if (blacklist.typeBlacklist().contains(action.identifier())
                || blacklist.objectBlacklist().contains(action.object())
                || blacklist.objectBlacklist().contains(action.oldObject())
                || blacklist.sourceBlacklist().contains(action.sourceName())
                || blacklist.sourceBlacklist().contains("@" + (action.sourceProfile() == null
                ? "null" : action.sourceProfile().getName()))
                || action.world() != null && blacklist.worldBlacklist().contains(action.world())) {
            return false;
        }
        synchronized (lock) {
            if (stopping) return false;
            actions.addLast(action);
            return true;
        }
    }

    public int size() {
        synchronized (lock) { return actions.size(); }
    }

    public void start() {
        synchronized (lock) {
            if (writer != null || stopping) return;
            writer = new Thread(this::runWriter, "SculkProtect Action Queue");
            writer.setDaemon(true);
            writer.start();
        }
    }

    private void runWriter() {
        try {
            while (true) {
                List<ActionRecord> batch;
                synchronized (lock) {
                    var settings = config.values().database();
                    if (!stopping && actions.size() < settings.batchSize()) {
                        long millis = settings.batchDelay() * 50L;
                        if (actions.isEmpty() || millis > 0) {
                            lock.wait(Math.max(50, millis));
                        }
                    }
                    if (stopping && actions.isEmpty()) {
                        return;
                    }
                    batch = snapshotBatch();
                }
                if (!batch.isEmpty()) {
                    if (write(batch)) {
                        removeHead(batch.size());
                        for (ActionRecord action : batch) {
                            ActionEvents.ACTION_LOGGED.invoker().onActionLogged(action);
                        }
                    } else {
                        TimeUnit.SECONDS.sleep(1);
                    }
                }
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private List<ActionRecord> snapshotBatch() {
        int limit = config.values().database().batchSize();
        List<ActionRecord> batch = new ArrayList<>(Math.min(actions.size(), limit));
        for (ActionRecord action : actions) {
            if (batch.size() >= limit) break;
            batch.add(action);
        }
        return batch;
    }

    private boolean write(List<ActionRecord> batch) {
        try {
            database.insertBatch(batch).get();
            return true;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception failure) {
            LOGGER.warn("Could not write action batch. Retrying.", failure);
            return false;
        }
    }

    private void removeHead(int count) {
        synchronized (lock) {
            for (int i = 0; i < count; i++) actions.removeFirst();
        }
    }

    public void stopWithoutDrain() {
        Thread worker;
        int queued;
        synchronized (lock) {
            stopping = true;
            worker = writer;
            queued = actions.size();
            lock.notifyAll();
        }
        if (worker != null) {
            worker.interrupt();
        }
        if (queued > 0) {
            LOGGER.warn("Skipping database drain because saving is disabled. {} actions were not written.", queued);
        }
    }

    public void drain() {
        Thread worker;
        synchronized (lock) {
            if (writer == null && !actions.isEmpty()) {
                start();
            }
            stopping = true;
            worker = writer;
            lock.notifyAll();
        }

        long timeout = TimeUnit.MINUTES.toNanos(config.values().database().queueTimeoutMin());
        long start = System.nanoTime();
        try {
            while (worker != null && worker.isAlive()) {
                long remaining = timeout - (System.nanoTime() - start);
                if (remaining <= 0) {
                    worker.interrupt();
                    break;
                }
                int queued = size();
                if (queued > 0) {
                    LOGGER.warn("Waiting for {} queued actions to be written", queued);
                }
                long check = TimeUnit.SECONDS.toNanos(config.values().database().queueCheckDelaySec());
                TimeUnit.NANOSECONDS.timedJoin(worker, Math.min(remaining, check));
            }
        } catch (InterruptedException interrupted) {
            if (worker != null) {
                worker.interrupt();
            }
            Thread.currentThread().interrupt();
        }

        int queued = size();
        if (queued == 0) {
            LOGGER.info("Successfully drained database queue");
        } else {
            LOGGER.warn("Database drain timed out. {} actions still in queue. Data may be lost.", queued);
        }
    }
}
