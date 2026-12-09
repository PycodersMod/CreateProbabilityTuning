package com.pycoder.createprobabilitytuning.mixin;

import com.pycoder.createprobabilitytuning.nbt.PlacedProcessData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.ArrayList;
import java.util.List;

/** Restores CPT processing history to a placed block's item drop. */
@Mixin(Block.class)
public abstract class BlockDropProcessMixin {
    @Redirect(
            method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;"))
    private static List<ItemStack> cpt$restoreProcessData(
            BlockState state, ServerLevel level, BlockPos pos, BlockEntity blockEntity, Entity breaker, ItemStack tool) {
        List<ItemStack> drops = new ArrayList<>(Block.getDrops(state, level, pos, blockEntity, breaker, tool));
        ItemStack stored = PlacedProcessData.get(level).get(pos, state.getBlock().asItem());
        if (stored.isEmpty()) {
            return drops;
        }

        boolean restored = false;
        for (int i = 0; i < drops.size(); i++) {
            ItemStack drop = drops.get(i);
            if (!restored && drop.getItem() == stored.getItem()) {
                drops.set(i, stored.copyWithCount(drop.getCount()));
                restored = true;
            }
        }
        // A block may have no item drop (for example, with an incompatible tool); do not
        // leave a stale position entry that could leak onto a later block at this location.
        PlacedProcessData.get(level).remove(pos);
        return drops;
    }
}
