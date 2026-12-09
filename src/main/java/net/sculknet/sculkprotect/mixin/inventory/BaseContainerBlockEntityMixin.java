package net.sculknet.sculkprotect.mixin.inventory;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.sculknet.sculkprotect.hook.InventoryPosition;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(BaseContainerBlockEntity.class)
abstract class BaseContainerBlockEntityMixin implements InventoryPosition {
    @Override
    public BlockPos sculkprotect$position() {
        return ((BaseContainerBlockEntity) (Object) this).getBlockPos();
    }
}
