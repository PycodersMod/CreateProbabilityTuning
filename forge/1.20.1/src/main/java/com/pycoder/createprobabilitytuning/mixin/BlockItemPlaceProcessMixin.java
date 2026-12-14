package com.pycoder.createprobabilitytuning.mixin;

import com.pycoder.createprobabilitytuning.nbt.PlacedProcessData;
import com.pycoder.createprobabilitytuning.nbt.ProcessData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Persists processing history from a dropped block item back onto its placed position. */
@Mixin(BlockItem.class)
public abstract class BlockItemPlaceProcessMixin {
    @Unique private static final ThreadLocal<Placement> CPT$PLACEMENT = new ThreadLocal<>();

    @Inject(method = "place(Lnet/minecraft/world/item/context/BlockPlaceContext;)Lnet/minecraft/world/InteractionResult;",
            at = @At("HEAD"))
    private void cpt$capturePlacement(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
        ItemStack stack = context.getItemInHand();
        CPT$PLACEMENT.set(new Placement(context, stack.copyWithCount(1), ((BlockItem) (Object) this).getBlock()));
    }

    @Inject(method = "place(Lnet/minecraft/world/item/context/BlockPlaceContext;)Lnet/minecraft/world/InteractionResult;",
            at = @At("RETURN"))
    private void cpt$restorePlacedData(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
        Placement placement = CPT$PLACEMENT.get();
        CPT$PLACEMENT.remove();
        if (placement == null || !cir.getReturnValue().consumesAction()
                || !(context.getLevel() instanceof ServerLevel level)
                || !ProcessData.hasAttempts(placement.stack())) return;
        if (level.getBlockState(context.getClickedPos()).is(placement.block())) {
            PlacedProcessData.get(level).put(context.getClickedPos(), placement.stack());
        }
    }

    @Unique
    private record Placement(BlockPlaceContext context, ItemStack stack, net.minecraft.world.level.block.Block block) {}
}
