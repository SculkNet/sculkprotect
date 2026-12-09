package net.sculknet.sculkprotect.action;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;
import net.sculknet.sculkprotect.database.ActionDatabase;

public final class ActionRegistry {
    private final ConcurrentMap<String, Supplier<? extends ActionType>> factories = new ConcurrentHashMap<>();
    private volatile ActionDatabase database;

    public void open(ActionDatabase database) {
        this.database = database;
        for (BuiltinAction type : BuiltinAction.values()) {
            register(() -> type);
        }
    }

    public void close() {
        database = null;
        factories.clear();
    }

    public void register(Supplier<? extends ActionType> factory) {
        String id = Objects.requireNonNull(factory.get().identifier(), "Action identifier");
        if (id.isEmpty() || id.length() > 16) {
            throw new IllegalArgumentException("Action identifiers must contain between 1 and 16 characters");
        }
        ActionDatabase active = database;
        if (active == null) {
            throw new IllegalStateException("The action database is not open");
        }
        factories.putIfAbsent(id, factory);
        active.registerType(id).exceptionally(error -> {
            com.mojang.logging.LogUtils.getLogger().warn("Could not register action type {}", id, error);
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
