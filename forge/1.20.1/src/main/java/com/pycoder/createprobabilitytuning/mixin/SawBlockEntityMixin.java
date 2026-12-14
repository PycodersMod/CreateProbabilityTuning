package com.pycoder.createprobabilitytuning.mixin;

import com.pycoder.createprobabilitytuning.create.CreateHook;
import com.pycoder.createprobabilitytuning.recipe.ProcessingDecision;
import com.simibubi.create.Create;
import com.simibubi.create.content.kinetics.saw.CuttingRecipe;
import com.simibubi.create.content.kinetics.saw.SawBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingInventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Hooks Create's saw-specific direct CuttingRecipe roll path. */
@Mixin(value = SawBlockEntity.class, remap = false)
public abstract class SawBlockEntityMixin {
    @Shadow public ProcessingInventory inventory;
    @Unique private ItemStack cpt$sourceInput = ItemStack.EMPTY;

    @Inject(method = "applyRecipe()V", at = @At("HEAD"))
    private void cpt$captureInput(CallbackInfo ci) {
        cpt$sourceInput = inventory.getStackInSlot(0).copyWithCount(1);
    }

    @Redirect(method = "applyRecipe()V", at = @At(value = "INVOKE", target =
            "Lcom/simibubi/create/content/kinetics/saw/CuttingRecipe;rollResults()Ljava/util/List;"))
    private List<ItemStack> cpt$rollCuttingResults(CuttingRecipe recipe) {
        CreateHook hook = CreateHook.active();
        SawBlockEntity self = (SawBlockEntity) (Object) this;
        var level = self.getLevel();
        if (hook == null || level == null || cpt$sourceInput.isEmpty()) return recipe.rollResults();
        ProcessingDecision decision = hook.handleFinalProcessing(level, recipe, cpt$sourceInput,
                recipe.getRollableResults(), Create.RANDOM, self.getBlockPos(), "create:mechanical_saw");
        if (decision.status() == ProcessingDecision.Status.DISABLED
                || decision.status() == ProcessingDecision.Status.UNAVAILABLE) return recipe.rollResults();
        return decision.outputs();
    }

    @Inject(method = "applyRecipe()V", at = @At("RETURN"))
    private void cpt$clearInput(CallbackInfo ci) {
        cpt$sourceInput = ItemStack.EMPTY;
    }
}
