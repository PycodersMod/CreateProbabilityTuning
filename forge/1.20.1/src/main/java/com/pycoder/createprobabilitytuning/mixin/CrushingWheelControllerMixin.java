package com.pycoder.createprobabilitytuning.mixin;

import com.pycoder.createprobabilitytuning.create.CreateHook;
import com.pycoder.createprobabilitytuning.recipe.ProcessingDecision;
import com.simibubi.create.Create;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Intercepts Create's direct crushing result roll, which bypasses RecipeApplier. */
@Mixin(value = CrushingWheelControllerBlockEntity.class, remap = false)
public abstract class CrushingWheelControllerMixin {
    @Shadow public com.simibubi.create.content.processing.recipe.ProcessingInventory inventory;
    @Unique private ItemStack cpt$sourceInput = ItemStack.EMPTY;

    @Inject(method = "applyRecipe()V", at = @At("HEAD"))
    private void cpt$captureInput(CallbackInfo ci) {
        cpt$sourceInput = inventory.getStackInSlot(0).copyWithCount(1);
    }

    @Redirect(method = "applyRecipe()V", at = @At(value = "INVOKE", target =
            "Lcom/simibubi/create/content/processing/recipe/ProcessingRecipe;rollResults()Ljava/util/List;"))
    private List<ItemStack> cpt$rollCrushingResults(ProcessingRecipe<?> recipe) {
        CreateHook hook = CreateHook.active();
        var level = ((net.minecraft.world.level.block.entity.BlockEntity) (Object) this).getLevel();
        if (hook == null || level == null || cpt$sourceInput.isEmpty()) return recipe.rollResults();
        var self = (CrushingWheelControllerBlockEntity) (Object) this;
        ProcessingDecision decision = hook.handleFinalProcessing(level, recipe, cpt$sourceInput,
                recipe.getRollableResults(), Create.RANDOM, self.getBlockPos(), "create:crushing_wheel");
        if (decision.status() == ProcessingDecision.Status.DISABLED
                || decision.status() == ProcessingDecision.Status.UNAVAILABLE) return recipe.rollResults();
        return decision.outputs();
    }

    @Inject(method = "applyRecipe()V", at = @At("RETURN"))
    private void cpt$clearInput(CallbackInfo ci) {
        cpt$sourceInput = ItemStack.EMPTY;
    }
}
