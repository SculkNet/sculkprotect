package net.sculknet.sculkprotect.preview;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.core.Direction;
//? if fabric {
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
//?}
import net.sculknet.sculkprotect.api.ActionRecord;
import net.sculknet.sculkprotect.action.ActionRegistry;
import net.sculknet.sculkprotect.api.ActionType;
import net.sculknet.sculkprotect.api.SearchParams;
import net.sculknet.sculkprotect.util.ContainerHelper;
import net.sculknet.sculkprotect.message.Messages;

/** Sends per-player temporary world views for pending reversals. */
public final class PreviewService {
    private static volatile PreviewService active;
    private final ActionRegistry actions;
    private final Messages messages;
    private final Map<UUID, Preview> previews = new HashMap<>();

    public PreviewService(ActionRegistry actions, Messages messages) {
        this.actions = actions;
        this.messages = messages;
        active = this;
//? if fabric {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> previews.remove(handler.player.getUUID()));
        net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register(
                (player, from, to) -> previews.remove(player.getUUID()));
//?} else {
/*
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) ->
                previews.remove(event.getEntity().getUUID()));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) ->
                previews.remove(event.getEntity().getUUID()));
*/
//?}
    }

    public static PreviewService active() { return active; }

    public boolean show(ServerPlayer player, SearchParams params, boolean restore, List<ActionRecord> records) {
        if (records.isEmpty()) return false;
        cancel(player);
        Preview preview = new Preview(params, restore);
        previews.put(player.getUUID(), preview);
        player.sendSystemMessage(messages.text(player.createCommandSourceStack(), "text.sculkprotect.preview.start", records.size()));
        for (ActionRecord record : records) {
            ActionType type = actions.get(record.identifier());
            if (type != null) type.preview(record, player, restore, new Sink(player, preview));
        }
        return true;
    }

    public boolean cancel(ServerPlayer player) {
        Preview preview = previews.remove(player.getUUID());
        if (preview == null) return false;
        for (BlockKey key : preview.blocks) {
            if (player.level().dimension().location().equals(key.dimension)) {
                player.connection.send(new ClientboundBlockUpdatePacket(key.position, player.level().getBlockState(key.position)));
            }
        }
        cleanup(player, preview);
        return true;
    }

    public Pending takeForApply(ServerPlayer player) {
        Preview preview = previews.remove(player.getUUID());
        if (preview == null) return null;
        cleanup(player, preview);
        return new Pending(preview.params, preview.restore);
    }

    /** Applies pending item effects to a copy of the complete menu slot list. */
    public List<ItemStack> previewContents(ServerPlayer player, BlockPos position, List<ItemStack> contents) {
        Preview preview = previews.get(player.getUUID());
        if (preview == null) return contents;
        List<ItemEffect> effects = preview.items.get(new BlockKey(player.level().dimension().location(), position.immutable()));
        if (effects == null) return contents;
        List<ItemStack> result = contents.stream().map(ItemStack::copy).toList();
        SimpleContainer temporary = new SimpleContainer(result.size());
        for (int i = 0; i < result.size(); i++) temporary.setItem(i, result.get(i));
        for (ItemEffect effect : effects) {
            if (effect.add) ContainerHelper.add(effect.stack.copy(), temporary);
            else ContainerHelper.remove(effect.stack.copy(), temporary);
        }
        List<ItemStack> changed = new ArrayList<>(result.size());
        for (int i = 0; i < temporary.getContainerSize(); i++) changed.add(temporary.getItem(i).copy());
        return changed;
    }

    private static void cleanup(ServerPlayer player, Preview preview) {
        for (Entity entity : preview.spawned) {
            ServerLevel world = (ServerLevel) entity.level();
            if (world.getEntity(entity.getId()) == null) {
                player.connection.send(new ClientboundRemoveEntitiesPacket(entity.getId()));
            }
        }
        for (Entity entity : preview.hidden) {
            if (entity.isAlive() && entity.level() == player.level()) {
                showEntity(player, entity);
            }
        }
    }

    private static void showEntity(ServerPlayer player, Entity entity) {
        ServerEntity tracker = new ServerEntity(player.serverLevel(), entity, 1, false, player.connection::send);
//? if fabric {
        tracker.sendPairingData(player, player.connection::send);
//?} else {
/*
        tracker.sendPairingData(player, new net.neoforged.neoforge.network.bundle.PacketAndPayloadAcceptor<>(player.connection::send));
*/
//?}
    }

    public record Pending(SearchParams params, boolean restore) { }

    private static final class Preview {
        final SearchParams params;
        final boolean restore;
        final Set<BlockKey> blocks = new HashSet<>();
        final List<Entity> spawned = new ArrayList<>();
        final List<Entity> hidden = new ArrayList<>();
        final Map<BlockKey, List<ItemEffect>> items = new HashMap<>();
        Preview(SearchParams params, boolean restore) {
            this.params = params;
            this.restore = restore;
        }
    }
    private record BlockKey(net.minecraft.resources.ResourceLocation dimension, BlockPos position) { }
    private record ItemEffect(ItemStack stack, boolean add) { }

    private final class Sink implements ActionType.PreviewSink {
        private final ServerPlayer player;
        private final Preview preview;
        Sink(ServerPlayer player, Preview preview) {
            this.player = player;
            this.preview = preview;
        }
        @Override public void block(ServerLevel world, BlockPos position, net.minecraft.world.level.block.state.BlockState state) {
            if (world == player.level()) {
                BlockPos pos = position.immutable();
                preview.blocks.add(new BlockKey(world.dimension().location(), pos));
                player.connection.send(new ClientboundBlockUpdatePacket(pos, state));
            }
        }
        @Override public void item(ServerLevel world, BlockPos position, ItemStack stack, boolean add) {
            BlockPos pos = position.immutable();
            var state = world.getBlockState(pos);
            if (state.getBlock() instanceof ChestBlock chestBlock
                    && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                    && ChestBlock.getContainer(chestBlock, state, world, pos, true) != null) {
                Direction side = ChestBlock.getConnectedDirection(state);
                BlockPos other = pos.relative(side);
                preview.items.computeIfAbsent(new BlockKey(world.dimension().location(), other), ignored -> new ArrayList<>()).add(new ItemEffect(stack.copy(), add));
            }
            preview.items.computeIfAbsent(new BlockKey(world.dimension().location(), pos), ignored -> new ArrayList<>()).add(new ItemEffect(stack.copy(), add));
        }
        @Override public void entity(Entity entity, boolean show) {
            if (entity.level() != player.level()) return;
            if (show) {
                preview.spawned.add(entity);
                showEntity(player, entity);
            } else {
                preview.hidden.add(entity);
                player.connection.send(new ClientboundRemoveEntitiesPacket(entity.getId()));
            }
        }
    }
}
