package com.pycoder.createprobabilitytuning.api;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Immutable snapshot supplied when CPT resolves a configured failure. */
public record FailureContext(ResourceLocation recipeId, ItemStack input, int attempt,
                             String machineType, Level level, BlockPos position) {
    public FailureContext {
        if (recipeId == null) throw new IllegalArgumentException("recipeId is required");
        input = input == null ? ItemStack.EMPTY : input.copy();
        if (attempt < 1) throw new IllegalArgumentException("attempt must be positive");
        machineType = machineType == null ? "unknown" : machineType;
        position = position == null ? null : position.immutable();
    }

    @Override public ItemStack input() { return input.copy(); }
    @Override public BlockPos position() { return position == null ? null : position.immutable(); }
}
