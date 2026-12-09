package net.sculknet.sculkprotect.mixin.fluids;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockSource;
import net.minecraft.world.item.ItemStack;
import net.sculknet.sculkprotect.hook.HookContext;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(targets = "net.minecraft.core.dispenser.DispenseItemBehavior$24")
abstract class BucketDispenserBehaviorMixin {
    @WrapMethod(method = "execute")
    private ItemStack sculkprotect$captureDispense(BlockSource source, ItemStack stack,
                                             Operation<ItemStack> original) {
        return new HookContext("redstone", null).capture(() -> original.call(source, stack));
    }
}
