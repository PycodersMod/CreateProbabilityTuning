package com.pycoder.createprobabilitytuning.api;

import net.minecraft.world.item.ItemStack;

/** Explicit outcome for a probability failure. Retained/replacement stacks are emitted by the processing machine. */
public record FailureResult(FailureAction action, ItemStack input) {
    public FailureResult {
        if (action == null) throw new IllegalArgumentException("action is required");
        input = input == null ? ItemStack.EMPTY : input.copy();
        if (action == FailureAction.REPLACE && input.isEmpty()) {
            throw new IllegalArgumentException("replacement input cannot be empty");
        }
    }

    @Override public ItemStack input() { return input.copy(); }

    public static FailureResult consume() { return new FailureResult(FailureAction.CONSUME, ItemStack.EMPTY); }
    public static FailureResult retain(ItemStack original) { return new FailureResult(FailureAction.RETAIN, original); }
    public static FailureResult replace(ItemStack replacement) { return new FailureResult(FailureAction.REPLACE, replacement); }
}
