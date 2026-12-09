package net.sculknet.sculkprotect.action;

import net.sculknet.sculkprotect.api.ActionType;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;
import net.sculknet.sculkprotect.database.ActionDatabase;

public final class ActionRegistry {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private final ConcurrentMap<String, Supplier<? extends ActionType>> factories = new ConcurrentHashMap<>();
    private volatile ActionDatabase database;

    public ActionRegistry() {
        for (BuiltinAction type : BuiltinAction.values()) {
            factories.put(type.identifier(), () -> type);
        }
    }

    public synchronized void open(ActionDatabase database) {
        this.database = database;
        for (String id : factories.keySet()) {
            registerType(database, id);
        }
    }

    public synchronized void close() {
        database = null;
    }

    public void register(Supplier<? extends ActionType> factory) {
        Objects.requireNonNull(factory, "Action factory");
        ActionType type = Objects.requireNonNull(factory.get(), "Action type");
        String id = Objects.requireNonNull(type.identifier(), "Action identifier");
        if (id.isEmpty() || id.length() > 16) {
            throw new IllegalArgumentException("Action identifiers must contain between 1 and 16 characters");
        }
        synchronized (this) {
            if (factories.putIfAbsent(id, factory) != null) {
                LOGGER.warn("Action type {} is already registered", id);
                return;
            }
            if (database != null) {
                registerType(database, id);
            }
        }
    }

    private static void registerType(ActionDatabase database, String id) {
        database.registerType(id).exceptionallyAsync(error -> {
            LOGGER.warn("Could not register action type {}", id, error);
            return null;
        });
    }

    public ActionType get(String id) {
        Supplier<? extends ActionType> factory = factories.get(id);
        return factory == null ? null : factory.get();
    }

    public boolean contains(String id) {
        return factories.containsKey(id);
    }

    public List<String> identifiers() {
        return factories.keySet().stream().sorted().toList();
    }
}
