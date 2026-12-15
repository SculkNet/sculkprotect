package net.sculknet.sculkprotect.compat;

import java.util.List;
import java.util.Set;
//? if fabric {
import net.fabricmc.loader.api.FabricLoader;
//?}
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class SculkProtectMixinPlugin implements IMixinConfigPlugin {
    private static final String SOPHISTICATED_STORAGE_PREFIX =
            "net.sculknet.sculkprotect.mixin.compat.sophisticatedstorage.";

    private static final String SUPPLEMENTARIES_PREFIX =
            "net.sculknet.sculkprotect.mixin.compat.supplementaries.";
    private static final String MOONLIGHT_PREFIX =
            "net.sculknet.sculkprotect.mixin.compat.moonlight.";
    private static final String BETTEREND_PREFIX =
            "net.sculknet.sculkprotect.mixin.compat.betterend.";

    private static boolean isModLoaded(String modId) {
//? if fabric {
        return FabricLoader.getInstance().isModLoaded(modId);
//?} else {
/*
        return net.neoforged.fml.loading.LoadingModList.get().getModFileById(modId) != null;
*/
//?}
    }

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
            return isModLoaded("sophisticatedstorage");
//?} else {
/*
            return false;
*/
//?}
        }
        if (mixinClassName.startsWith(SUPPLEMENTARIES_PREFIX)) {
            return isModLoaded("supplementaries");
        }
        if (mixinClassName.startsWith(MOONLIGHT_PREFIX)) {
            return isModLoaded("moonlight");
        }
        if (mixinClassName.startsWith(BETTEREND_PREFIX)) {
//? if fabric {
            return isModLoaded("betterend");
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
        if (isModLoaded("betterend")) {
            mixins.add("compat.betterend.PedestalBlockMixin");
        }
//?}
//? if fabric && =1.20.1 {
        if (isModLoaded("sophisticatedstorage")) {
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
        if (isModLoaded("supplementaries")) {
            mixins.addAll(List.of(
                    "compat.supplementaries.ServerBoundSetTextHolderPacketMixin",
                    "compat.supplementaries.TextHolderMixin",
                    "compat.supplementaries.BlackboardBlockTileMixin",
                    "compat.supplementaries.ServerBoundSetSpeakerBlockPacketMixin"));
        }
        if (isModLoaded("moonlight")) {
            mixins.add("compat.moonlight.ItemDisplayTileMixin");
        }
        return mixins;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
