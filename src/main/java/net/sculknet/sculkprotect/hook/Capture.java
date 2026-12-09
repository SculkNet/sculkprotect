package net.sculknet.sculkprotect.hook;

import com.mojang.authlib.GameProfile;
import java.time.Instant;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.sculknet.sculkprotect.api.ActionRecord;
import net.sculknet.sculkprotect.config.SculkProtectConfig;
import net.sculknet.sculkprotect.queue.ActionQueue;
import net.sculknet.sculkprotect.util.SerializationHelper;

public final class Capture {
//? if <1.21 {
    private static final ResourceLocation AIR = new ResourceLocation("minecraft", "air");
//?} else {
/*
    private static final ResourceLocation AIR = ResourceLocation.fromNamespaceAndPath("minecraft", "air");
*/
//?}
    private static Supplier<ActionQueue> queue = () -> null;

    private static SculkProtectConfig config;

    private Capture() {
    }

    public static void register(Supplier<ActionQueue> activeQueue, SculkProtectConfig settings) {
        config = settings;
        queue = activeQueue;
    }

    public static boolean active() {
        return !HookContext.suppressed() && queue.get() != null;
    }

    public static CompoundTag snapshot(BlockEntity entity) {
//? if <1.21 {
        return entity == null ? null : entity.saveWithoutMetadata();
//?} else {
/*
        if (entity == null || entity.getLevel() == null) return null;
        return SerializationHelper.saveBlockEntity(entity, entity.getLevel().registryAccess());
*/
//?}
    }

    public static CompoundTag snapshot(Entity entity) {
        return SerializationHelper.saveEntity(entity);
    }

    public static GameProfile profile(Entity player) {
        return player instanceof ServerPlayer serverPlayer ? serverPlayer.getGameProfile() : null;
    }

    public static void block(String type, ServerLevel world, BlockPos pos, BlockState before, BlockState after,
                             CompoundTag entity, String source, GameProfile player) {
        emit(type, world, pos, BuiltInRegistries.BLOCK.getKey(after.getBlock()), BuiltInRegistries.BLOCK.getKey(before.getBlock()),
                SerializationHelper.saveBlockState(after), SerializationHelper.saveBlockState(before), source, player, text(entity));
    }

    public static void inventory(String type, ServerLevel world, BlockPos pos, ItemStack stack, String source, LivingEntity actor) {
        if (actor != null) {
            source = actor instanceof ServerPlayer ? "player" : "unknown";
        }
        emit(type, world, pos, BuiltInRegistries.ITEM.getKey(stack.getItem()), AIR, null, null,
                source, profile(actor), stack(stack, world));
    }

    public static void itemEntity(String type, ItemEntity entity, ItemStack stack, CompoundTag data, Entity actor) {
        if (entity.level() instanceof ServerLevel world) {
            boolean pickup = "item-pick-up".equals(type);
            emit(type, world, entity.blockPosition(), BuiltInRegistries.ITEM.getKey(stack.getItem()), AIR,
                    pickup ? null : text(data), pickup ? text(data) : null, "player", profile(actor), stack(stack, world));
        }
    }

    public static void killed(ServerLevel world, BlockPos pos, Entity entity, DamageSource damage) {
        Entity cause = damage.getEntity();
        String source = cause instanceof ServerPlayer ? "player"
                : cause == null ? damage.getMsgId() : BuiltInRegistries.ENTITY_TYPE.getKey(cause.getType()).getPath();
        killed(world, pos, entity, source, profile(cause));
    }

    public static void killed(ServerLevel world, BlockPos pos, Entity entity, String source, GameProfile player) {
        emit("entity-kill", world, pos, BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                AIR, null, null, source, player, text(snapshot(entity)));
    }

    public static void entityChange(ServerLevel world, BlockPos pos, CompoundTag before, Entity entity,
                                    ItemStack stack, Entity actor, String source) {
        CompoundTag after = snapshot(entity);
        if (!after.equals(before)) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            emit("entity-change", world, pos, id, id, text(after), text(before), source, profile(actor), stack(stack, world));
        }
    }

    public static void ride(String type, Entity vehicle, ServerPlayer player) {
        if (vehicle.level() instanceof ServerLevel world) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType());
            emit(type, world, vehicle.blockPosition(), id, id, text(snapshot(vehicle)), null, "player", profile(player), null);
        }
    }

    public static void session(String type, ServerPlayer player) {
        if (player.level() instanceof ServerLevel world) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(player.getType());
            emit(type, world, player.blockPosition(), id, AIR, null, null, "player", profile(player), null);
        }
    }

    public static void chat(ServerPlayer player, String message) {
        if (active() && config.values().actions().logChat()) {
            playerText("player-chat", player, message);
        }
    }

    public static void command(ServerPlayer player, String command) {
        if (active() && config.values().actions().logCommands()) {
            playerText("player-command", player, command);
        }
    }

    private static void playerText(String type, ServerPlayer player, String text) {
        emit(type, player.serverLevel(), player.blockPosition(), BuiltInRegistries.ENTITY_TYPE.getKey(player.getType()),
                AIR, null, null, "player", profile(player), text);
    }

    public static void entitySpawn(ServerLevel world, Entity entity, String source, GameProfile player) {
        if (active() && config.values().actions().logEntitySpawns()) {
            emit("entity-spawn", world, entity.blockPosition(), BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                    AIR, null, null, source, player, text(snapshot(entity)));
        }
    }

    private static String text(CompoundTag data) {
        return data == null ? null : data.toString();
    }

    private static String stack(ItemStack stack, ServerLevel world) {
        return stack == null ? null : SerializationHelper.saveItemStack(stack, world.registryAccess());
    }

    private static void emit(String identifier, ServerLevel world, BlockPos pos, ResourceLocation object,
                             ResourceLocation oldObject, String current, String prior, String source,
                             GameProfile player, String extra) {
        ActionQueue active = queue.get();
        if (active != null && !HookContext.suppressed()) {
            active.enqueue(ActionRecord.builder(identifier).timestamp(Instant.now()).position(pos)
                    .world(world.dimension().location()).object(object).oldObject(oldObject)
                    .objectState(current).oldObjectState(prior).sourceName(source)
                    .sourceProfile(player).extraData(extra).build());
        }
    }
}
