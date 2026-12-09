package net.sculknet.sculkprotect.action;

import net.sculknet.sculkprotect.api.ActionRecord;
import net.sculknet.sculkprotect.api.ActionType;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.sculknet.sculkprotect.hook.HookContext;
import net.sculknet.sculkprotect.util.ContainerHelper;
import net.sculknet.sculkprotect.util.SerializationHelper;
import net.sculknet.sculkprotect.util.WorldHelper;
import org.slf4j.Logger;

public enum BuiltinAction implements ActionType {
    BLOCK_BREAK("block-break"),
    BLOCK_PLACE("block-place"),
    BLOCK_CHANGE("block-change"),
    ITEM_INSERT("item-insert"),
    ITEM_REMOVE("item-remove"),
    ITEM_PICK_UP("item-pick-up"),
    ITEM_DROP("item-drop"),
    ENTITY_SPAWN("entity-spawn"),
    ENTITY_KILL("entity-kill"),
    ENTITY_CHANGE("entity-change"),
    ENTITY_MOUNT("entity-mount"),
    ENTITY_DISMOUNT("entity-dismount"),
    PLAYER_JOIN("player-join"),
    PLAYER_QUIT("player-quit"),
    PLAYER_CHAT("player-chat"),
    PLAYER_COMMAND("player-command");

    private static final Logger LOGGER = LogUtils.getLogger();
    private final String identifier;

    BuiltinAction(String identifier) {
        this.identifier = identifier;
    }

    @Override
    public String identifier() {
        return identifier;
    }

    @Override
    public boolean rollback(ActionRecord record, MinecraftServer server) {
        return reverse(record, server, false);
    }

    @Override
    public boolean restore(ActionRecord record, MinecraftServer server) {
        return reverse(record, server, true);
    }

    private boolean reverse(ActionRecord record, MinecraftServer server, boolean restore) {
        ServerLevel world = WorldHelper.find(server, record.world());
        if (world == null || !world.hasChunkAt(record.position())) {
            return false;
        }
        return HookContext.withoutCapture(() -> {
            try {
                return switch (this) {
                    case BLOCK_BREAK, BLOCK_PLACE, BLOCK_CHANGE -> changeBlock(record, world, restore);
                    case ITEM_INSERT, ITEM_REMOVE -> changeInventory(record, world, (this == ITEM_INSERT) == restore);
                    case ITEM_PICK_UP, ITEM_DROP -> changeItemEntity(record, world, restore);
                    case ENTITY_KILL -> reverseEntity(record, world, restore, true);
                    case ENTITY_SPAWN -> reverseEntity(record, world, !restore, false);
                    case ENTITY_CHANGE -> loadEntity(record, world, restore);
                    case ENTITY_MOUNT, ENTITY_DISMOUNT, PLAYER_JOIN, PLAYER_QUIT, PLAYER_CHAT, PLAYER_COMMAND -> false;
                };
            } catch (CommandSyntaxException | RuntimeException error) {
                LOGGER.warn("Could not reverse action {} ({})", record.id(), identifier, error);
                return false;
            }
        });
    }

    private boolean changeBlock(ActionRecord record, ServerLevel world, boolean restore) throws CommandSyntaxException {
        BlockState state = blockState(record, world, restore);
        BlockPos pos = record.position();
        boolean loadData = (this == BLOCK_PLACE) == restore;
        CompoundTag snapshot = loadData && state.hasBlockEntity() ? parse(record.extraData()) : null;
        boolean changed = world.setBlock(pos, state, Block.UPDATE_ALL);
        if (!changed && world.getBlockState(pos) != state) {
            return false;
        }
        if (snapshot != null) {
            BlockEntity target = world.getBlockEntity(pos);
            if (target != null) {
//? if <1.21 {
                target.load(snapshot);
//?} else {
/*
                target.loadWithComponents(snapshot, world.registryAccess());
*/
//?}
                target.setChanged();
                world.getChunkSource().blockChanged(pos);
            }
        }
        return true;
    }

    private static BlockState blockState(ActionRecord record, ServerLevel world, boolean restore)
            throws CommandSyntaxException {
        return SerializationHelper.loadBlockState(restore ? record.object() : record.oldObject(),
                restore ? record.objectState() : record.oldObjectState(), world);
    }

    private static boolean changeInventory(ActionRecord record, ServerLevel world, boolean add) {
        ItemStack stack = SerializationHelper.loadItemStack(record.extraData(), world.registryAccess());
        if (stack.isEmpty()) {
            return false;
        }
        BlockPos pos = record.position();
        Container container = ContainerHelper.find(world, pos);
        if (container != null) {
            return add ? ContainerHelper.add(stack, container) : ContainerHelper.remove(stack, container);
        }
        if (add ? ContainerHelper.addStorage(world, pos, stack) : ContainerHelper.removeStorage(world, pos, stack)) {
            return true;
        }
        if (!stack.is(Items.WRITTEN_BOOK) && !stack.is(Items.WRITABLE_BOOK)) {
            return false;
        }
        BlockEntity blockEntity = world.getBlockEntity(pos);
        return add ? ContainerHelper.addBook(blockEntity, stack) : ContainerHelper.removeBook(blockEntity);
    }

    private boolean changeItemEntity(ActionRecord record, ServerLevel world, boolean restore)
            throws CommandSyntaxException {
        CompoundTag snapshot = parse(this == ITEM_DROP ? record.objectState() : record.oldObjectState());
        UUID uuid = uuid(snapshot);
        if (uuid == null) {
            return false;
        }
        Entity existing = world.getEntity(uuid);
        boolean add = (this == ITEM_DROP) == restore;
        if (!add) {
            return discard(existing, EntityType.ITEM);
        }
        if (existing != null) {
            return existing.getType() == EntityType.ITEM;
        }
        Entity item = create(EntityType.ITEM, world, snapshot);
        return item != null && world.addFreshEntity(item);
    }

    private static boolean reverseEntity(ActionRecord record, ServerLevel world, boolean remove, boolean revive)
            throws CommandSyntaxException {
        CompoundTag snapshot = parse(record.extraData());
        UUID uuid = uuid(snapshot);
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(record.object()).orElse(null);
        if (uuid == null || type == null || type == EntityType.PLAYER) {
            return false;
        }
        Entity existing = world.getEntity(uuid);
        if (remove) {
            return discard(existing, type);
        }
        if (existing != null) {
            return false;
        }
        Entity entity = revive ? revived(type, world, snapshot) : create(type, world, snapshot);
        return entity != null && world.addFreshEntity(entity);
    }

    private static Entity revived(EntityType<?> type, ServerLevel world, CompoundTag snapshot) {
        Entity entity = create(type, world, snapshot);
        if (entity == null) {
            return null;
        }
        entity.setDeltaMovement(Vec3.ZERO);
        entity.setRemainingFireTicks(0);
        if (entity instanceof LivingEntity living) {
            living.setHealth(living.getMaxHealth());
        }
        return entity;
    }

    private static Entity create(EntityType<?> type, ServerLevel world, CompoundTag snapshot) {
        Entity entity = type.create(world);
        if (entity != null) {
            entity.load(snapshot);
            if (!world.hasChunkAt(entity.blockPosition())) {
                return null;
            }
        }
        return entity;
    }

    private static boolean loadEntity(ActionRecord record, ServerLevel world, boolean restore)
            throws CommandSyntaxException {
        CompoundTag snapshot = parse(restore ? record.objectState() : record.oldObjectState());
        UUID uuid = uuid(snapshot);
        Entity entity = uuid == null ? null : world.getEntity(uuid);
        if (entity == null || entity instanceof ServerPlayer
                || !BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).equals(record.object())) {
            return false;
        }
        if (!(entity instanceof LivingEntity) && !(entity instanceof HangingEntity)) {
            return false;
        }
        if (entity instanceof ItemFrame frame) {
            frame.setItem(ItemStack.EMPTY);
        }
        entity.load(snapshot);
        return true;
    }

    private static boolean discard(Entity entity, EntityType<?> type) {
        if (entity == null || entity.getType() != type || entity instanceof ServerPlayer) {
            return false;
        }
        entity.discard();
        return true;
    }

    private static CompoundTag parse(String data) throws CommandSyntaxException {
        return data == null ? null : TagParser.parseTag(data);
    }

    private static UUID uuid(CompoundTag snapshot) {
        return snapshot != null && snapshot.hasUUID("UUID") ? snapshot.getUUID("UUID") : null;
    }

    @Override
    public void preview(ActionRecord record, ServerPlayer player, boolean restore, PreviewSink sink) {
        ServerLevel world = WorldHelper.find(player.getServer(), record.world());
        if (world == null) {
            return;
        }
        try {
            switch (this) {
                case BLOCK_BREAK, BLOCK_PLACE, BLOCK_CHANGE -> {
                    if (world == player.serverLevel()) {
                        sink.block(world, record.position(), blockState(record, world, restore));
                    }
                }
                case ITEM_INSERT, ITEM_REMOVE -> {
                    ItemStack stack = SerializationHelper.loadItemStack(record.extraData(), world.registryAccess());
                    if (!stack.isEmpty()) {
                        sink.item(world, record.position(), stack, (this == ITEM_INSERT) == restore);
                    }
                }
                case ENTITY_KILL, ENTITY_SPAWN -> {
                    if (world == player.serverLevel()) {
                        boolean kill = this == ENTITY_KILL;
                        previewEntity(record, world, kill == restore, kill, sink);
                    }
                }
                default -> { }
            }
        } catch (CommandSyntaxException | RuntimeException error) {
            LOGGER.warn("Could not preview action {} ({})", record.id(), identifier, error);
        }
    }

    private static void previewEntity(ActionRecord record, ServerLevel world, boolean remove, boolean revive,
                                      PreviewSink sink)
            throws CommandSyntaxException {
        CompoundTag snapshot = parse(record.extraData());
        UUID uuid = uuid(snapshot);
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(record.object()).orElse(null);
        if (uuid != null && type != null && type != EntityType.PLAYER) {
            Entity entity = world.getEntity(uuid);
            if (!remove && entity == null) {
                entity = revive ? revived(type, world, snapshot) : create(type, world, snapshot);
            } else if (!remove) {
                return;
            }
            if (entity != null && entity.getType() == type) {
                sink.entity(entity, !remove);
            }
        }
    }
}
