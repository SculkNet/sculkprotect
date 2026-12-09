package net.sculknet.sculkprotect.network;

import com.mojang.logging.LogUtils;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
//? if fabric {
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import me.lucko.fabric.api.permissions.v0.Permissions;
//?} else {
/*
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
*/
//?}
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
//? if >=1.21 {
/*
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
*/
//?}
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.sculknet.sculkprotect.api.ActionRecord;
import net.sculknet.sculkprotect.api.SearchParams;
import net.sculknet.sculkprotect.api.SearchResult;
import net.sculknet.sculkprotect.command.QueryParser;
import net.sculknet.sculkprotect.command.SculkProtectCommands;
import net.sculknet.sculkprotect.core.SculkProtectRuntime;
import net.sculknet.sculkprotect.message.Messages;
import org.slf4j.Logger;

/** Server side handlers for the SculkProtect client protocol. */
public final class SculkProtectNetwork {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int PROTOCOL = 2;
    private static final int NO_PERMISSION = 0, EXECUTING = 1, COMPLETE = 2, ERROR = 3;
    public static final ResourceLocation ACTION = id("action"), INSPECT = id("inspect"), SEARCH = id("search"),
            HANDSHAKE = id("handshake"), RESPONSE = id("response"), ROLLBACK = id("rollback"), PURGE = id("purge");
//? if <1.21 {
    private static ResourceLocation id(String path) { return new ResourceLocation("sculkprotect", path); }
//?} else {
/*
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("sculkprotect", path); }
*/
//?}

    private final SculkProtectRuntime runtime;
    private final QueryParser queries;
    private final Messages messages;
    private final SculkProtectCommands commands;
    private final Set<UUID> compatible = ConcurrentHashMap.newKeySet();
    private volatile boolean registered;

    public SculkProtectNetwork(SculkProtectRuntime runtime, QueryParser queries, Messages messages,
                        SculkProtectCommands commands) {
        this.runtime = runtime;
        this.queries = queries;
        this.messages = messages;
        this.commands = commands;
//? if fabric {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> compatible.remove(handler.player.getUUID()));
//?} else {
/*
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) ->
                compatible.remove(event.getEntity().getUUID()));
*/
//?}
//? if fabric && >=1.21 {
/*
        installFabricPayloads();
*/
//?}
    }

    public void register() {
        if (registered || !runtime.config().values().networking()) return;
        registered = true;
//? if <1.21 {
        receive(HANDSHAKE, this::handshake);
        receive(INSPECT, this::inspect);
        receive(SEARCH, this::search);
        receive(ROLLBACK, this::reverse);
        receive(PURGE, this::purge);
//?}
    }

//? if <1.21 {
    private static void receive(ResourceLocation channel, BiConsumer<ServerPlayer, FriendlyByteBuf> receiver) {
        ServerPlayNetworking.registerGlobalReceiver(channel, (server, player, handler, buffer, sender) -> {
            FriendlyByteBuf copy = new FriendlyByteBuf(buffer.copy());
            server.execute(() -> {
                try {
                    if (!player.hasDisconnected()) receiver.accept(player, copy);
                } finally {
                    copy.release();
                }
            });
        });
    }
//?}

    public void unregister() {
//? if <1.21 {
        if (registered) {
            ServerPlayNetworking.unregisterGlobalReceiver(HANDSHAKE);
            ServerPlayNetworking.unregisterGlobalReceiver(INSPECT);
            ServerPlayNetworking.unregisterGlobalReceiver(SEARCH);
            ServerPlayNetworking.unregisterGlobalReceiver(ROLLBACK);
            ServerPlayNetworking.unregisterGlobalReceiver(PURGE);
        }
//?}
        compatible.clear();
        registered = false;
    }

//? if >=1.21 {
/*
    private record Packet(Type<Packet> type, byte[] bytes) implements CustomPacketPayload {
        static StreamCodec<RegistryFriendlyByteBuf, Packet> codec(Type<Packet> type) {
            return StreamCodec.of((buf, packet) -> buf.writeBytes(packet.bytes), buf -> {
                byte[] bytes = new byte[buf.readableBytes()];
                buf.readBytes(bytes);
                return new Packet(type, bytes);
            });
        }
    }

    private void receive(ServerPlayer player, Packet packet) {
        if (!registered || player.hasDisconnected()) return;
        ResourceLocation channel = packet.type().id();
        FriendlyByteBuf buffer = new FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(packet.bytes()));
        try {
            if (channel.equals(HANDSHAKE)) handshake(player, buffer);
            else if (channel.equals(INSPECT)) inspect(player, buffer);
            else if (channel.equals(SEARCH)) search(player, buffer);
            else if (channel.equals(ROLLBACK)) reverse(player, buffer);
            else if (channel.equals(PURGE)) purge(player, buffer);
        } finally {
            buffer.release();
        }
    }
*/
//?}

//? if fabric && >=1.21 {
/*
    private void installFabricPayloads() {
        for (ResourceLocation channel : java.util.List.of(HANDSHAKE, ACTION, RESPONSE)) {
            var type = new CustomPacketPayload.Type<Packet>(channel);
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(type, Packet.codec(type));
        }
        for (ResourceLocation channel : java.util.List.of(HANDSHAKE, INSPECT, SEARCH, ROLLBACK, PURGE)) {
            var type = new CustomPacketPayload.Type<Packet>(channel);
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(type, Packet.codec(type));
            ServerPlayNetworking.registerGlobalReceiver(type, (packet, context) -> receive(context.player(), packet));
        }
    }
*/
//?}

//? if neoforge {
/*
    public void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(Integer.toString(PROTOCOL)).optional();
        var handshake = new CustomPacketPayload.Type<Packet>(HANDSHAKE);
        registrar.playBidirectional(handshake, Packet.codec(handshake), (packet, context) -> {
            if (context.player() instanceof ServerPlayer player) receive(player, packet);
        });
        for (ResourceLocation channel : java.util.List.of(ACTION, RESPONSE)) {
            var type = new CustomPacketPayload.Type<Packet>(channel);
            registrar.playToClient(type, Packet.codec(type), (packet, context) -> {});
        }
        for (ResourceLocation channel : java.util.List.of(INSPECT, SEARCH, ROLLBACK, PURGE)) {
            var type = new CustomPacketPayload.Type<Packet>(channel);
            registrar.playToServer(type, Packet.codec(type), (packet, context) -> {
                if (context.player() instanceof ServerPlayer player) receive(player, packet);
            });
        }
    }
*/
//?}

    private static void send(ServerPlayer player, ResourceLocation channel, FriendlyByteBuf buffer) {
//? if <1.21 {
        ServerPlayNetworking.send(player, channel, buffer);
//?} else {
/*
        byte[] bytes = new byte[buffer.readableBytes()];
        try {
            buffer.readBytes(bytes);
        } finally {
            buffer.release();
        }
        Packet packet = new Packet(new CustomPacketPayload.Type<>(channel), bytes);
*/
//?}
//? if fabric && >=1.21 {
/*
        if (ServerPlayNetworking.canSend(player, channel)) ServerPlayNetworking.send(player, packet);
*/
//?}
//? if neoforge {
/*
        if (player.connection.hasChannel(channel)) PacketDistributor.sendToPlayer(player, packet);
*/
//?}
    }

    public boolean compatible(ServerPlayer player) { return compatible.contains(player.getUUID()); }

    public void sendResults(ServerPlayer player, SearchResult result) {
        sendOnePage(player, result);
        sendRemaining(player, SEARCH, result.params(), result.page() + 1, result.totalPages(), false);
    }

    private void handshake(ServerPlayer player, FriendlyByteBuf buf) {
        if (!allowed(player, "sculkprotect.networking", 3)) return;
        CompoundTag info;
        try {
            info = readHandshake(buf);
        } catch (java.io.IOException | RuntimeException error) {
            return;
        }
        if (info == null) {
            player.sendSystemMessage(messages.text(player.createCommandSourceStack(), "text.sculkprotect.network.no_mod_info"));
            return;
        }
        int version = info.getInt("protocol_version");
        if (version != PROTOCOL) {
            player.sendSystemMessage(messages.text(player.createCommandSourceStack(), "text.sculkprotect.network.protocols_mismatched", PROTOCOL, version));
            return;
        }
        compatible.add(player.getUUID());
        var identifiers = runtime.actions().identifiers();
        FriendlyByteBuf answer = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        answer.writeInt(PROTOCOL);
        answer.writeUtf(SculkProtectCommands.version());
        answer.writeInt(identifiers.size());
        identifiers.forEach(answer::writeUtf);
        send(player, HANDSHAKE, answer);
    }

    private static CompoundTag readHandshake(FriendlyByteBuf buf) throws java.io.IOException {
//? if <1.21 {
        return buf.readNbt();
//?} else {
/*
        if (buf.getByte(buf.readerIndex()) == 0) return null;
        // Protocol 2 uses the named NBT root from the original handshake.
        return net.minecraft.nbt.NbtIo.read(new io.netty.buffer.ByteBufInputStream(buf),
                net.minecraft.nbt.NbtAccounter.create(2097152L));
*/
//?}
    }

    private void inspect(ServerPlayer player, FriendlyByteBuf buf) {
        if (!allowed(player, "sculkprotect.commands.inspect", 3)) {
            response(player, INSPECT, NO_PERMISSION);
            return;
        }
        try {
            BlockPos pos = buf.readBlockPos();
            int pages = buf.readInt();
            response(player, INSPECT, EXECUTING);
            SearchParams params = SearchParams.builder().bounds(new net.minecraft.world.level.levelgen.structure.BoundingBox(
                    pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY(), pos.getZ()))
                    .worlds(Set.of(SearchParams.allow(player.level().dimension().location()))).build();
            runPages(player, INSPECT, params, pages, true);
        } catch (RuntimeException error) { response(player, INSPECT, ERROR); }
    }

    private void search(ServerPlayer player, FriendlyByteBuf buf) {
        if (!allowed(player, "sculkprotect.commands.search", 3)) {
            response(player, SEARCH, NO_PERMISSION);
            return;
        }
        try {
            SearchParams params = queries.parse(player.createCommandSourceStack(), buf.readUtf());
            int pages = buf.readInt();
            commands.cache(player.createCommandSourceStack(), params);
            response(player, SEARCH, EXECUTING);
            runPages(player, SEARCH, params, pages, false);
        } catch (Exception error) { response(player, SEARCH, ERROR); }
    }

    private void runPages(ServerPlayer player, ResourceLocation channel, SearchParams params, int pages, boolean packetOnly) {
        int count = Math.max(0, pages);
        if (packetOnly) commands.cache(player.createCommandSourceStack(), params);
        if (count == 0) {
            response(player, channel, COMPLETE);
            return;
        }
        runtime.database().search(params, 1, runtime.config().values().search().pageSize()).whenComplete((first, failure) ->
                player.getServer().execute(() -> {
                    if (failure != null) {
                        LOGGER.warn("Network search failed", failure);
                        response(player, channel, ERROR);
                        return;
                    }
                    int end = Math.min(count, first.totalPages());
                    sendPage(player, first, packetOnly);
                    sendRemaining(player, channel, params, 2, end, packetOnly);
                }));
    }

    private void sendRemaining(ServerPlayer player, ResourceLocation channel, SearchParams params, int page, int end, boolean packetOnly) {
        if (page > end) {
            response(player, channel, COMPLETE);
            return;
        }
        runtime.database().search(params, page, runtime.config().values().search().pageSize()).whenComplete((result, failure) ->
                player.getServer().execute(() -> {
                    if (failure != null) {
                        LOGGER.warn("Network search page failed", failure);
                        response(player, channel, ERROR);
                        return;
                    }
                    sendPage(player, result, packetOnly);
                    sendRemaining(player, channel, params, page + 1, end, packetOnly);
                }));
    }

    private void sendPage(ServerPlayer player, SearchResult result, boolean packetOnly) {
        if (packetOnly || compatible(player)) result.actions().forEach(action -> sendAction(player, action));
        else sendOnePage(player, result);
    }

    private void sendOnePage(ServerPlayer player, SearchResult result) {
        if (compatible(player)) {
            result.actions().forEach(action -> sendAction(player, action));
            return;
        }
        commands.chatResults(player.createCommandSourceStack(), result, null);
    }

    private void reverse(ServerPlayer player, FriendlyByteBuf buf) {
        if (!allowed(player, "sculkprotect.commands.rollback", 3)) {
            response(player, ROLLBACK, NO_PERMISSION);
            return;
        }
        try {
            boolean restore = buf.readBoolean();
            var source = player.createCommandSourceStack();
            SearchParams params = queries.parse(source, buf.readUtf());
            queries.checkSpecificity(source, params);
            response(player, ROLLBACK, EXECUTING);
            commands.reverse(source, params, restore, false)
                    .whenComplete((ignored, error) -> player.getServer().execute(() -> {
                        if (error != null) LOGGER.warn("Network reversal failed", error);
                        response(player, ROLLBACK, error == null ? COMPLETE : ERROR);
                    }));
        } catch (Exception error) { response(player, ROLLBACK, ERROR); }
    }

    private void purge(ServerPlayer player, FriendlyByteBuf buf) {
        if (!allowed(player, "sculkprotect.commands.purge", runtime.config().values().search().purgePermissionLevel())) {
            response(player, PURGE, NO_PERMISSION);
            return;
        }
        try {
            SearchParams params = queries.parse(player.createCommandSourceStack(), buf.readUtf());
            if (!queries.hasFilters(params)) {
                response(player, PURGE, ERROR);
                return;
            }
            response(player, PURGE, EXECUTING);
            runtime.database().purge(params).whenComplete((count, error) -> player.getServer().execute(() -> {
                if (error != null) {
                    LOGGER.warn("Network purge failed", error);
                    response(player, PURGE, ERROR);
                } else {
                    response(player, PURGE, COMPLETE);
                }
            }));
        } catch (Exception error) { response(player, PURGE, ERROR); }
    }

    private boolean allowed(ServerPlayer player, String permission, int fallback) {
//? if fabric {
        return registered && Permissions.check(player, permission, fallback);
//?} else {
/*
        return registered && player.hasPermissions(fallback);
*/
//?}
    }

    private void response(ServerPlayer player, ResourceLocation channel, int code) {
        if (player.hasDisconnected()) return;
        FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        buf.writeResourceLocation(channel);
        buf.writeInt(code);
        send(player, RESPONSE, buf);
    }

    private void sendAction(ServerPlayer player, ActionRecord action) {
        if (player.hasDisconnected()) return;
        String extra = action.extraData() == null ? "" : action.extraData();
        if (extra.length() > Short.MAX_VALUE
                || extra.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > Short.MAX_VALUE) {
            LOGGER.warn("Action {} is too large for the client protocol", action.id());
            return;
        }
        FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        buf.writeBlockPos(action.position());
        buf.writeUtf(action.identifier());
//? if <1.21 {
        buf.writeResourceLocation(action.world() == null ? new ResourceLocation("minecraft", "overworld") : action.world());
//?} else {
/*
        buf.writeResourceLocation(action.world() == null ? ResourceLocation.fromNamespaceAndPath("minecraft", "overworld") : action.world());
*/
//?}
        buf.writeResourceLocation(action.oldObject());
        buf.writeResourceLocation(action.object());
        buf.writeUtf(action.sourceProfile() == null ? "@" + action.sourceName() : action.sourceProfile().getName());
        buf.writeLong(action.timestamp().getEpochSecond());
        buf.writeBoolean(action.rolledBack());
        buf.writeUtf(extra);
        send(player, ACTION, buf);
    }

}
