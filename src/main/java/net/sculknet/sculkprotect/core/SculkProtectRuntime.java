package net.sculknet.sculkprotect.core;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.concurrent.CompletableFuture;
import java.util.Set;
//? if fabric {
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
//?} else {
/*
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
*/
//?}
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.sculknet.sculkprotect.action.ActionRegistry;
import net.sculknet.sculkprotect.api.SculkProtectApi;
import net.sculknet.sculkprotect.command.SculkProtectCommands;
import net.sculknet.sculkprotect.command.QueryParser;
import net.sculknet.sculkprotect.api.SearchParams;
import net.sculknet.sculkprotect.config.SculkProtectConfig;
import net.sculknet.sculkprotect.database.ActionDatabase;
import net.sculknet.sculkprotect.database.BuiltinDataSource;
import net.sculknet.sculkprotect.queue.ActionQueue;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.message.Messages;
import net.sculknet.sculkprotect.network.SculkProtectNetwork;
import net.sculknet.sculkprotect.preview.PreviewService;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

public final class SculkProtectRuntime {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile SculkProtectApi publicApi;
    private final SculkProtectConfig config;
    private final ActionRegistry actions = new ActionRegistry();
    private final ExtensionManagerImpl extensions = new ExtensionManagerImpl();
    private final SculkProtectApi api;
    private final SculkProtectCommands commands;
    private final SculkProtectNetwork network;
    private final ReversalService reversals;
    private volatile ActionQueue queue;
    private volatile ActionDatabase database;
    private volatile MinecraftServer server;
    private volatile boolean saveAllowed;

    public SculkProtectRuntime(SculkProtectConfig config) {
        this.config = config;
        api = new SculkProtectApiImpl(this, extensions);
        Messages messages = new Messages(config);
        reversals = new ReversalService(this, messages);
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

//? if neoforge {
/*
    public void registerPayloadHandlers(net.neoforged.bus.api.IEventBus modBus) {
        modBus.addListener(network::registerPayloadHandlers);
    }
*/
//?}

    public void registerLifecycle() {
        // Extensions can read the API during discovery.
        publicApi = api;
        extensions.discover();
        config.writeExtensionDefaults(extensions.configSpecs());
        commands.register();
        Capture.register(this::queue, config);
//? if fabric {
        ServerMessageEvents.CHAT_MESSAGE.register((message, player, parameters) ->
                Capture.chat(player, message.signedContent()));
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, entity) -> {
            if (world instanceof ServerLevel level && player instanceof ServerPlayer serverPlayer && Capture.active()) {
                Capture.block("block-break", level, pos, state, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                        Capture.snapshot(entity), "player", Capture.profile(serverPlayer));
            }
        });
        ServerLifecycleEvents.SERVER_STARTING.register(this::start);
        ServerLifecycleEvents.SERVER_STARTED.register(this::updateSaveGate);
        ServerTickEvents.END_SERVER_TICK.register(this::updateSaveGate);
        ServerTickEvents.END_SERVER_TICK.register(ignored -> reversals.tick());
        ServerLifecycleEvents.SERVER_STOPPING.register(this::stopping);
        ServerLifecycleEvents.SERVER_STOPPED.register(this::stop);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, current) -> playerJoined(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, current) -> playerQuit(handler.player));
//?} else {
/*
        NeoForge.EVENT_BUS.addListener((ServerChatEvent event) -> Capture.chat(event.getPlayer(), event.getRawText()));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.BreakEvent event) -> {
            if (event.getLevel() instanceof ServerLevel level && event.getPlayer() instanceof ServerPlayer player && Capture.active()) {
                Capture.block("block-break", level, event.getPos(), event.getState(),
                        net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                        Capture.snapshot(level.getBlockEntity(event.getPos())), "player", Capture.profile(player));
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStartingEvent event) -> start(event.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> updateSaveGate(event.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            updateSaveGate(event.getServer());
            reversals.tick();
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> stopping(event.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> stop(event.getServer()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) playerJoined(player);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) playerQuit(player);
        });
*/
//?}
    }

    private void playerJoined(ServerPlayer player) {
        ActionDatabase active = database;
        if (active != null) {
            active.playerJoined(player.getGameProfile()).exceptionally(error -> {
                LOGGER.warn("Could not save player join for {}", player.getGameProfile().getName(), error);
                return null;
            });
        }
        if (Capture.active()) {
            Capture.session("player-join", player);
        }
    }

    private void playerQuit(ServerPlayer player) {
        if (Capture.active()) {
            Capture.session("player-quit", player);
        }
    }

    private void start(MinecraftServer server) {
        ActionDatabase active = openDatabase(server);
        actions.open(active);
        reversals.open();
        extensions.databaseOpened(api);
        network.register();
        prepareDatabase(active);
    }

    private ActionDatabase openDatabase(MinecraftServer server) {
        this.server = server;
        saveAllowed = false;
        SculkProtectConfig.Database settings = config.values().database();
        Path directory = settings.location() == null ? server.getWorldPath(LevelResource.ROOT) : settings.location();
        var source = extensions.selectDataSource(directory);
        if (source == null) {
            source = BuiltinDataSource.create(settings);
        }
        ActionDatabase active = new ActionDatabase(source, directory, () -> saveAllowed,
                () -> config.values().database().logSQL(), actions::contains);
        try {
            active.open(settings.updateSchema());
        } catch (SQLException | RuntimeException error) {
            active.close();
            throw new IllegalStateException("Could not open the SculkProtect database at " + directory, error);
        }
        database = active;
        queue = new ActionQueue(config, active);
        LOGGER.info("SculkProtect database tables are ready");
        return active;
    }

    private void prepareDatabase(ActionDatabase active) {
        ActionQueue actionQueue = queue;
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

    // Reversals close before the world save, so that no world change follows it.
    private void stopping(MinecraftServer server) {
        updateSaveGate(server);
        reversals.close();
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
        updateSaveGate(server);
        reversals.finishStop();
        ActionDatabase active = database;
        database = null;
        actions.close();
        if (active != null) {
            try {
                active.close();
            } finally {
                extensions.databaseClosed();
            }
        }
        this.server = null;
    }

    /** The API instance for {@link net.sculknet.sculkprotect.SculkProtect#getApi()}, or null before initialization. */
    public static SculkProtectApi publicApi() {
        return publicApi;
    }

    public void reload() throws IOException {
        config.forceReload();
        if (config.values().networking()) {
            network.register();
        } else {
            network.unregister();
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

    public ReversalService reversals() {
        return reversals;
    }

    boolean saveAllowed() {
        return saveAllowed;
    }
}
