package net.sculknet.sculkprotect.compat;

import java.util.List;
import java.util.Set;
//? if fabric && =1.20.1 {
import net.fabricmc.loader.api.FabricLoader;
//?}
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class SculkProtectMixinPlugin implements IMixinConfigPlugin {
    private static final String SOPHISTICATED_STORAGE_PREFIX =
            "net.sculknet.sculkprotect.mixin.compat.sophisticatedstorage.";

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.startsWith(SOPHISTICATED_STORAGE_PREFIX)) {
//? if fabric && =1.20.1 {
            return FabricLoader.getInstance().isModLoaded("sophisticatedstorage");
//?} else {
/*
            return false;
*/
//?}
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        var mixins = new java.util.ArrayList<String>();
//? if fabric {
        mixins.add("entities.SnowGolemMixin");
//?}
//? if fabric && =1.20.1 {
        if (FabricLoader.getInstance().isModLoaded("sophisticatedstorage")) {
            mixins.addAll(List.of(
                    "compat.sophisticatedstorage.ControllerBlockEntityMixin",
                    "compat.sophisticatedstorage.LimitedBarrelBlockEntityMixin",
                    "compat.sophisticatedstorage.StorageBlockEntityMixin",
                    "compat.sophisticatedstorage.StorageContainerMenuMixin",
                    "compat.sophisticatedstorage.StorageInventorySlotMixin"));
        }
//?}
//? if >=1.21 {
/*
        mixins.add("fluids.AbstractCauldronBlockMixin");
*/
//?}
        return mixins;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
