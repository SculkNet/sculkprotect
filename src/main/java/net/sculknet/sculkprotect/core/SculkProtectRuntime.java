package net.sculknet.sculkprotect.core;

import com.mojang.logging.LogUtils;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.concurrent.CompletableFuture;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.sculknet.sculkprotect.SculkProtect;
import net.sculknet.sculkprotect.action.ActionRegistry;
import net.sculknet.sculkprotect.api.ActionEvents;
import net.sculknet.sculkprotect.api.SculkProtectApi;
import net.sculknet.sculkprotect.api.SculkProtectExtension;
import net.sculknet.sculkprotect.command.SculkProtectCommands;
import net.sculknet.sculkprotect.command.QueryParser;
import net.sculknet.sculkprotect.api.SearchParams;
import net.sculknet.sculkprotect.config.SculkProtectConfig;
import net.sculknet.sculkprotect.database.ActionDatabase;
import net.sculknet.sculkprotect.queue.ActionQueue;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.message.Messages;
import net.sculknet.sculkprotect.network.SculkProtectNetwork;
import net.sculknet.sculkprotect.preview.PreviewService;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

public final class SculkProtectRuntime {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final SculkProtectConfig config;
    private final ActionRegistry actions = new ActionRegistry();
    private final SculkProtectApi api;
    private final SculkProtectCommands commands;
    private final SculkProtectNetwork network;
    private volatile ActionQueue queue;
    private volatile ActionDatabase database;
    private volatile MinecraftServer server;
    private volatile boolean saveAllowed;

    public SculkProtectRuntime(SculkProtectConfig config) {
        this.config = config;
        api = new SculkProtectApi(this);
        Messages messages = new Messages(config);
        QueryParser queries = new QueryParser(this, messages);
        PreviewService previews = new PreviewService(actions, messages);
        commands = new SculkProtectCommands(this, messages, queries, previews);
        network = new SculkProtectNetwork(this, queries, messages, commands);
        commands.setNetworkOutput((player, result) -> {
            if (!network.compatible(player)) {
                return false;
            }
            network.sendResults(player, result);
            return true;
        });
    }

    public void registerLifecycle() {
        SculkProtect.setApi(api);
        for (SculkProtectExtension extension : FabricLoader.getInstance().getEntrypoints("sculkprotect", SculkProtectExtension.class)) {
            api.registerExtension(extension);
        }
        commands.register();
        Capture.register(this::queue);
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, entity) -> {
            if (world instanceof ServerLevel level && player instanceof ServerPlayer serverPlayer && Capture.active()) {
                ActionEvents.BLOCK_BREAK.invoker().record(level, pos, state, entity, serverPlayer);
            }
        });
        ServerLifecycleEvents.SERVER_STARTING.register(this::start);
        ServerLifecycleEvents.SERVER_STARTED.register(this::updateSaveGate);
        ServerTickEvents.END_SERVER_TICK.register(this::updateSaveGate);
        ServerLifecycleEvents.SERVER_STOPPING.register(this::updateSaveGate);
        ServerLifecycleEvents.SERVER_STOPPED.register(this::stop);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, current) -> {
            ActionDatabase active = database;
            if (active != null) {
                active.playerJoined(handler.player.getGameProfile()).exceptionally(error -> {
                    LOGGER.warn("Could not save player join for {}", handler.player.getGameProfile().getName(), error);
                    return null;
                });
            }
            if (Capture.active()) {
                Capture.session("player-join", handler.player);
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, current) -> {
            if (Capture.active()) {
                Capture.session("player-quit", handler.player);
            }
        });
    }

    private void start(MinecraftServer server) {
        this.server = server;
        saveAllowed = false;

        SculkProtectConfig.Database settings = config.values().database();
        Path directory = settings.location() == null ? server.getWorldPath(LevelResource.ROOT) : settings.location();
        ActionDatabase active = new ActionDatabase(api.extensions().selectDataSource(directory), directory, () -> saveAllowed,
                () -> config.values().database().logSQL(), actions::contains);
        try {
            active.open(settings.updateSchema());
        } catch (SQLException error) {
            active.close();
            throw new IllegalStateException("Could not open the SculkProtect database at " + directory, error);
        }
        database = active;
        ActionQueue actionQueue = new ActionQueue(config, active);
        queue = actionQueue;
        LOGGER.info("SculkProtect database tables are ready");

        actions.open(active);
        network.register();
        Set<ResourceLocation> objects = new LinkedHashSet<>(BuiltInRegistries.BLOCK.keySet());
        objects.addAll(BuiltInRegistries.ITEM.keySet());
        objects.addAll(BuiltInRegistries.ENTITY_TYPE.keySet());
        active.warmUp(objects).thenCompose(ignored -> {
            int retention = config.values().database().autoPurgeDays();
            if (retention <= 0) {
                return CompletableFuture.completedFuture(0);
            }
            LOGGER.info("Purging actions older than {} days", retention);
            return active.purge(SearchParams.builder().before(Instant.now().minus(retention, ChronoUnit.DAYS)).build())
                    .thenApply(count -> {
                        LOGGER.info("Purged {} actions", count);
                        return count;
                    });
        }).whenComplete((count, error) -> {
            if (error != null) {
                LOGGER.warn("Could not prepare the SculkProtect database", error);
            }
            actionQueue.start();
        });
    }

    private void updateSaveGate(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        saveAllowed = overworld != null && !overworld.noSave();
    }

    private void stop(MinecraftServer server) {
        network.unregister();
        commands.clear();
        ActionQueue actionQueue = queue;
        queue = null;
        if (actionQueue != null) {
            if (saveAllowed) {
                actionQueue.drain();
            } else {
                actionQueue.stopWithoutDrain();
            }
        }
        ActionDatabase active = database;
        database = null;
        actions.close();
        this.server = null;
        if (active != null) {
            active.close();
        }
    }

    public SculkProtectConfig config() {
        return config;
    }

    public ActionDatabase database() {
        return database;
    }

    public ActionQueue queue() {
        return queue;
    }

    public ActionRegistry actions() {
        return actions;
    }

    public MinecraftServer server() {
        return server;
    }
}
