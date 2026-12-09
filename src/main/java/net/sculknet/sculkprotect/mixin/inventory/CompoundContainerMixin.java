package net.sculknet.sculkprotect.mixin.inventory;

import net.minecraft.world.CompoundContainer;
import org.spongepowered.asm.mixin.Mixin;
import net.minecraft.world.Container;
import net.sculknet.sculkprotect.hook.CompoundContainerState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(CompoundContainer.class)
abstract class CompoundContainerMixin implements CompoundContainerState {
    @Shadow @Final private Container container1;
    @Shadow @Final private Container container2;

    @Override public Container sculkprotect$container(int index) { return index == 0 ? container1 : container2; }
}
