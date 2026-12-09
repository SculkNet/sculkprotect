package net.sculknet.sculkprotect.util;

import com.mojang.logging.LogUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.registries.Registries;
import org.slf4j.Logger;

public final class SerializationHelper {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String PROPERTIES = "Properties";

    private SerializationHelper() { }

    public static String saveBlockState(BlockState state) {
        return state == state.getBlock().defaultBlockState() ? null
                : NbtUtils.writeBlockState(state).getCompound(PROPERTIES).toString();
    }

    public static BlockState loadBlockState(ResourceLocation identifier, String properties, ServerLevel level) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var registry = level.registryAccess().registryOrThrow(Registries.BLOCK);
        var block = registry.getOptional(identifier);
        if (block.isEmpty()) {
            LOGGER.warn("Unknown block {}", identifier);
            return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }
        if (properties == null) return block.get().defaultBlockState();
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", identifier.toString());
        tag.put(PROPERTIES, TagParser.parseTag(properties));
        return NbtUtils.readBlockState(registry.asLookup(), tag);
    }

    public static CompoundTag itemStackTag(ItemStack stack, HolderLookup.Provider registries) {
//? if <1.21 {
        return (CompoundTag) ItemStack.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, stack)
                .getOrThrow(false, message -> { throw new IllegalStateException(message); });
//?} else {
/*
        return (CompoundTag) ItemStack.CODEC.encodeStart(registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), stack)
                .getOrThrow(IllegalStateException::new);
*/
//?}
    }

    public static String saveItemStack(ItemStack stack, HolderLookup.Provider registries) {
        return stack.isEmpty() ? null : itemStackTag(stack, registries).toString();
    }

    public static ItemStack loadItemStack(String data, HolderLookup.Provider registries) {
        try {
            CompoundTag tag = data == null ? new CompoundTag() : TagParser.parseTag(data);
//? if <1.21 {
            return ItemStack.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag)
                    .result().orElse(ItemStack.EMPTY);
//?} else {
/*
            var ops = registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
            if (tag.contains("Count", net.minecraft.nbt.Tag.TAG_BYTE)) {
                return net.minecraft.util.datafix.DataFixers.getDataFixer().update(
                                net.minecraft.util.datafix.fixes.References.ITEM_STACK,
                                new com.mojang.serialization.Dynamic<>(net.minecraft.nbt.NbtOps.INSTANCE, tag), 3465,
                                net.minecraft.SharedConstants.getCurrentVersion().getDataVersion().getVersion())
                        .convert(ops).read(ItemStack.CODEC).result().orElse(ItemStack.EMPTY);
            }
            return ItemStack.CODEC.parse(ops, tag).result().orElse(ItemStack.EMPTY);
*/
//?}
        } catch (Exception exception) {
            return ItemStack.EMPTY;
        }
    }

    public static ItemStack loadEntityChangeItem(String data, HolderLookup.Provider registries) {
        if (data == null) {
            return ItemStack.EMPTY;
        }
        try {
            TagParser.parseTag(data);
            return loadItemStack(data, registries);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException invalidTag) {
            ResourceLocation item = ResourceLocation.tryParse(data);
            return item == null ? ItemStack.EMPTY : net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .getOptional(item).map(net.minecraft.world.item.Item::getDefaultInstance).orElse(ItemStack.EMPTY);
        }
    }

    public static CompoundTag saveEntity(Entity entity) {
        return entity.saveWithoutId(new CompoundTag());
    }

    public static CompoundTag saveBlockEntity(BlockEntity blockEntity, HolderLookup.Provider registries) {
//? if <1.21 {
        return blockEntity.saveWithoutMetadata();
//?} else {
/*
        return blockEntity.saveWithoutMetadata(registries);
*/
//?}
    }
}
