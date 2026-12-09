package com.pycoder.createprobabilitytuning.mixin;

import com.pycoder.createprobabilitytuning.nbt.ProcessData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ItemStacks carrying CPT process state must stay isolated in inventories. */
@Mixin(ItemStack.class)
abstract class ProcessDataStackabilityMixin {
    @Inject(method = {"isStackable", "m_41753_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void cpt$preventProcessDataStacking(CallbackInfoReturnable<Boolean> callback) {
        ItemStack stack = (ItemStack) (Object) this;
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(ProcessData.NAMESPACE, 10)) {
            callback.setReturnValue(false);
        }
    }
}
