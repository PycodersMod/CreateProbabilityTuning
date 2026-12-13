package com.pycoder.createprobabilitytuning.create;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import java.util.Optional;

/** 保存序列装配的原始输入，失败时还原玩家交入的完整物品。 */
public final class SequenceOriginData {
    private static final String NAMESPACE = "CreateProbabilityTuning";
    private static final String KEY = "SequenceOrigin";
    private static final String RECIPE = "Recipe";
    private static final String STACK = "Stack";
    private SequenceOriginData() { }

    public static boolean has(ItemStack stack) {
        CompoundTag root = stack.getTag();
        return root != null && root.contains(NAMESPACE, 10) && root.getCompound(NAMESPACE).contains(KEY, 10);
    }

    public static void capture(ItemStack target, ResourceLocation recipeId, ItemStack origin, net.minecraft.core.RegistryAccess registries) {
        if (target.isEmpty() || origin.isEmpty() || has(target)) return;
        CompoundTag data = new CompoundTag();
        data.putString(RECIPE, recipeId.toString());
        data.put(STACK, origin.copyWithCount(1).save(new CompoundTag()));
        CompoundTag root = target.getOrCreateTag();
        CompoundTag mod = root.contains(NAMESPACE, 10) ? root.getCompound(NAMESPACE) : new CompoundTag();
        mod.put(KEY, data);
        root.put(NAMESPACE, mod);
    }

    public static Optional<ItemStack> read(ItemStack source, ResourceLocation recipeId, net.minecraft.core.RegistryAccess registries) {
        CompoundTag root = source.getTag();
        if (root == null || !root.contains(NAMESPACE, 10)) return Optional.empty();
        CompoundTag mod = root.getCompound(NAMESPACE);
        if (!mod.contains(KEY, 10)) return Optional.empty();
        CompoundTag data = mod.getCompound(KEY);
        if (!recipeId.toString().equals(data.getString(RECIPE)) || !data.contains(STACK, 10)) return Optional.empty();
        ItemStack decoded = ItemStack.of(data.getCompound(STACK));
        return decoded.isEmpty() ? Optional.empty() : Optional.of(decoded);
    }

    public static void clear(ItemStack target) {
        CompoundTag root = target.getTag();
        if (root == null || !root.contains(NAMESPACE, 10)) return;
        CompoundTag mod = root.getCompound(NAMESPACE);
        mod.remove(KEY);
        if (mod.isEmpty()) root.remove(NAMESPACE); else root.put(NAMESPACE, mod);
    }

    public static void copy(ItemStack source, ItemStack target) {
        CompoundTag root = source.getTag();
        if (root == null || !root.contains(NAMESPACE, 10) || !root.getCompound(NAMESPACE).contains(KEY, 10)) return;
        CompoundTag output = target.getOrCreateTag();
        CompoundTag mod = output.contains(NAMESPACE, 10) ? output.getCompound(NAMESPACE) : new CompoundTag();
        mod.put(KEY, root.getCompound(NAMESPACE).getCompound(KEY).copy());
        output.put(NAMESPACE, mod);
    }
}
