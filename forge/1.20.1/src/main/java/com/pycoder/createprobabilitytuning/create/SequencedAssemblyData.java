package com.pycoder.createprobabilitytuning.create;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Access to Create 6.0.8's 1.20.1 NBT-backed sequence state. */
public final class SequencedAssemblyData {
    private static final String KEY = "SequencedAssembly";
    private SequencedAssemblyData() { }
    public static boolean has(ItemStack stack) { return stack.hasTag() && stack.getTag().contains(KEY, 10); }
    public static void set(ItemStack stack, ResourceLocation id, int step, float progress) {
        CompoundTag root = stack.getOrCreateTag();
        CompoundTag state = new CompoundTag();
        state.putString("id", id.toString());
        state.putInt("Step", step);
        state.putFloat("Progress", progress);
        root.put(KEY, state);
    }
    public static State get(ItemStack stack) {
        if (!has(stack)) return null;
        CompoundTag data = stack.getTag().getCompound(KEY);
        ResourceLocation id = ResourceLocation.tryParse(data.getString("id"));
        return id == null ? null : new State(id, data.getInt("Step"), data.getFloat("Progress"));
    }
    public record State(ResourceLocation id, int step, float progress) { }
}
