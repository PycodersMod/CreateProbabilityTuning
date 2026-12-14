package com.pycoder.createprobabilitytuning.mixin;

import com.pycoder.createprobabilitytuning.create.CreateHook;
import com.pycoder.createprobabilitytuning.recipe.ProcessingDecision;
import com.simibubi.create.Create;
import com.simibubi.create.content.kinetics.millstone.MillstoneBlockEntity;
import com.simibubi.create.content.kinetics.millstone.MillingRecipe;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Intercepts Millstone's direct result roll, which bypasses RecipeApplier. */
@Mixin(value = MillstoneBlockEntity.class, remap = false)
public abstract class MillstoneBlockEntityMixin {
    @Shadow public net.minecraftforge.items.ItemStackHandler inputInv;
    @Unique private ItemStack cpt$sourceInput = ItemStack.EMPTY;

    @Inject(method = "process()V", at = @At("HEAD"))
    private void cpt$captureInput(CallbackInfo ci) {
        cpt$sourceInput = inputInv.getStackInSlot(0).copyWithCount(1);
    }

    @Redirect(method = "process()V", at = @At(value = "INVOKE", target =
            "Lcom/simibubi/create/content/kinetics/millstone/MillingRecipe;rollResults()Ljava/util/List;"))
    private List<ItemStack> cpt$rollMillingResults(MillingRecipe recipe) {
        CreateHook hook = CreateHook.active();
        var level = ((net.minecraft.world.level.block.entity.BlockEntity) (Object) this).getLevel();
        if (hook == null || level == null || cpt$sourceInput.isEmpty()) return recipe.rollResults();
        var self = (MillstoneBlockEntity) (Object) this;
        ProcessingDecision decision = hook.handleFinalProcessing(level, recipe, cpt$sourceInput,
                recipe.getRollableResults(), Create.RANDOM, self.getBlockPos(), "create:millstone");
        if (decision.status() == ProcessingDecision.Status.DISABLED
                || decision.status() == ProcessingDecision.Status.UNAVAILABLE) return recipe.rollResults();
        return decision.outputs();
    }

    @Inject(method = "process()V", at = @At("RETURN"))
    private void cpt$clearInput(CallbackInfo ci) {
        cpt$sourceInput = ItemStack.EMPTY;
    }
}
