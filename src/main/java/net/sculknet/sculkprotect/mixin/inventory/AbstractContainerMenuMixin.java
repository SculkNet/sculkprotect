package net.sculknet.sculkprotect.mixin.inventory;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.LecternMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;
import net.sculknet.sculkprotect.hook.Capture;
import net.sculknet.sculkprotect.hook.InventoryHooks;
import net.sculknet.sculkprotect.hook.InventoryKey;
import net.sculknet.sculkprotect.hook.InventoryMenuState;
import net.sculknet.sculkprotect.hook.InventorySlotState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerMenu.class)
abstract class AbstractContainerMenuMixin implements InventoryMenuState {
    @Unique private BlockPos sculkprotect$position;
    @Unique private ServerPlayer sculkprotect$player;
    @Unique private final Map<InventoryKey, Integer> sculkprotect$totals = new HashMap<>();

    @Override public void sculkprotect$position(BlockPos position) { sculkprotect$position = position == null ? null : position.immutable(); }
    @Override public BlockPos sculkprotect$position() { return sculkprotect$position; }
    @Override public void sculkprotect$player(ServerPlayer player) { sculkprotect$player = player; }

    @Override
    public void sculkprotect$changed(ItemStack before, ItemStack after) {
        if (before.isEmpty() && !after.isEmpty()) {
            sculkprotect$add(after, after.getCount());
        } else if (!before.isEmpty() && after.isEmpty()) {
            sculkprotect$add(before, -before.getCount());
        }
        else if (!before.isEmpty()) {
            sculkprotect$add(before, -before.getCount());
            sculkprotect$add(after, after.getCount());
        }
    }

    @Unique private void sculkprotect$add(ItemStack stack, int amount) {
//? if <1.21 {
        sculkprotect$totals.merge(new InventoryKey(stack.getItem(), stack.getTag() == null ? null : stack.getTag().copy()), amount, Integer::sum);
//?} else {
/*
        sculkprotect$totals.merge(new InventoryKey(stack.getItem(), stack.getComponentsPatch()), amount, Integer::sum);
*/
//?}
    }

    @Inject(method = "addSlot", at = @At("RETURN"))
    private void sculkprotect$trackSlot(Slot slot, CallbackInfoReturnable<Slot> cir) {
        InventorySlotState state = (InventorySlotState) slot;
        state.sculkprotect$menu((AbstractContainerMenu) (Object) this);
        state.sculkprotect$lastStack(slot.getItem().copy());
    }

    @Inject(method = "clickMenuButton", at = @At("HEAD"))
    private void sculkprotect$rememberButtonPlayer(Player player, int id, CallbackInfoReturnable<Boolean> cir) { sculkprotect$remember(player); }

    @Inject(method = "doClick", at = @At("HEAD"))
    private void sculkprotect$rememberClick(int slot, int button, ClickType type, Player player, CallbackInfo ci) { sculkprotect$remember(player); }

    @Inject(method = "clicked", at = @At("HEAD"))
    private void sculkprotect$rememberClicked(int slot, int button, ClickType type, Player player, CallbackInfo ci) { sculkprotect$remember(player); }

    @Inject(method = "clearContainer", at = @At("HEAD"))
    private void sculkprotect$rememberClear(Player player, Container container, CallbackInfo ci) { sculkprotect$remember(player); }

    @Unique private void sculkprotect$remember(Player player) { sculkprotect$player = player instanceof ServerPlayer serverPlayer ? serverPlayer : null; }

    @Inject(method = "removed", at = @At("HEAD"))
    private void sculkprotect$emitChanges(Player player, CallbackInfo ci) {
        if ((Object) this instanceof LecternMenu && player instanceof ServerPlayer serverPlayer) {
            net.sculknet.sculkprotect.hook.LecternContext.remove(serverPlayer.getUUID());
        }
        if (sculkprotect$position == null || !(player.level() instanceof ServerLevel world) || !Capture.active()) {
            return;
        }
        for (Map.Entry<InventoryKey, Integer> entry : sculkprotect$totals.entrySet()) {
            int amount = entry.getValue();
//? if <1.21 {
            int max = entry.getKey().item().getMaxStackSize();
//?} else {
/*
            int max = entry.getKey().stack(1).getMaxStackSize();
*/
//?}
            while (amount != 0) {
                int count = Math.min(Math.abs(amount), max);
//? if <1.21 {
                ItemStack stack = new ItemStack(entry.getKey().item(), count);
                if (entry.getKey().tag() != null) {
                    stack.setTag(entry.getKey().tag().copy());
                }
//?} else {
/*
                ItemStack stack = entry.getKey().stack(count);
*/
//?}
                if (amount > 0) {
                    Capture.inventory("item-insert", world, sculkprotect$position, stack, "player", sculkprotect$player);
                } else {
                    Capture.inventory("item-remove", world, sculkprotect$position, stack, "player", sculkprotect$player);
                }
                amount += amount > 0 ? -count : count;
            }
        }
    }
}
