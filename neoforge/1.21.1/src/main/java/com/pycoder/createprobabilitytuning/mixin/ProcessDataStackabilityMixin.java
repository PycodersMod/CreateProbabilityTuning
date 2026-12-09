package com.pycoder.createprobabilitytuning.mixin;

import com.pycoder.createprobabilitytuning.nbt.ProcessData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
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
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (customData.getUnsafe().contains(ProcessData.NAMESPACE, 10)) {
            callback.setReturnValue(false);
        }
    }
}
