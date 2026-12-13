package com.pycoder.createprobabilitytuning.mixin;

import com.pycoder.createprobabilitytuning.create.CreateHook;
import com.pycoder.createprobabilitytuning.create.SequencedAssemblyData;
import com.pycoder.createprobabilitytuning.create.SequenceOriginData;
import com.pycoder.createprobabilitytuning.nbt.ProcessData;
import com.simibubi.create.Create;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** CPT integration for Create 6.0.8's NBT-backed 1.20.1 sequence lifecycle. */
@Mixin(value = SequencedAssemblyRecipe.class, remap = false)
public abstract class SequencedAssemblyRecipeMixin {
    @Inject(method = "advance(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"), cancellable = true)
    private void cpt$handleFinalOutput(ItemStack input, CallbackInfoReturnable<ItemStack> callback) {
        SequencedAssemblyRecipe recipe = (SequencedAssemblyRecipe) (Object) this;
        SequencedAssemblyData.State state = SequencedAssemblyData.get(input);
        if (state == null || state.step() + 1 < recipe.getLoops() * recipe.getSequence().size()) return;
        CreateHook hook = CreateHook.active();
        if (hook != null) hook.handleSequencedFinalOutput(recipe.getId(), recipe, input, Create.RANDOM)
                .ifPresent(callback::setReturnValue);
    }

    @Inject(method = "advance(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;", at = @At("RETURN"))
    private void cpt$carryProcessData(ItemStack input, CallbackInfoReturnable<ItemStack> callback) {
        ItemStack result = callback.getReturnValue();
        if (result != null && !result.isEmpty()) {
            ProcessData.copyModData(input, result);
            SequenceOriginData.copy(input, result);
        }
    }
}
