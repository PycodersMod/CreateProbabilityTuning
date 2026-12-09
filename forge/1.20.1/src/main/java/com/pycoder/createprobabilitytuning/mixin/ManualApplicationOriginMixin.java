package com.pycoder.createprobabilitytuning.mixin;

import com.pycoder.createprobabilitytuning.recipe.RecipeOriginAccess;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.deployer.ManualApplicationRecipe;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ManualApplicationRecipe.class, remap = false)
public abstract class ManualApplicationOriginMixin {
    @Inject(method = "asDeploying(Lnet/minecraft/world/item/crafting/Recipe;)Lcom/simibubi/create/content/kinetics/deployer/DeployerApplicationRecipe;", at = @At("RETURN"))
    private static void cpt$setExplicitOrigin(Recipe<?> source, CallbackInfoReturnable<DeployerApplicationRecipe> callback) {
        DeployerApplicationRecipe result = callback.getReturnValue();
        if (result instanceof RecipeOriginAccess access) access.cpt$setOrigin(source.getId());
    }
}
