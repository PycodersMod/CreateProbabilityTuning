package com.pycoder.createprobabilitytuning.mixin;

import com.pycoder.createprobabilitytuning.create.CreateHook;
import com.pycoder.createprobabilitytuning.create.CreateOutputBridge;
import com.pycoder.createprobabilitytuning.recipe.ProcessingDecision;
import com.pycoder.createprobabilitytuning.nbt.PlacedProcessData;
import com.simibubi.create.content.kinetics.deployer.ManualApplicationRecipe;
import com.simibubi.create.foundation.utility.BlockHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * 覆盖 Create 中玩家右键应用物品的路径。
 *
 * Create 将此路径分为两个阶段：transformBlock 放置主要方块，随后 rollResults 掉落额外输出。
 * 在第一阶段作出判定，并在第二阶段使用该结果，避免失败操作留下变换后的方块或重复抽取概率。
 */
@Mixin(value = ManualApplicationRecipe.class, remap = false)
public abstract class ManualApplicationRecipeMixin {
    @Unique
    private static final ThreadLocal<Invocation> CPT$INVOCATION = new ThreadLocal<>();

    @Unique
    private static final ThreadLocal<net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock> CPT$EVENT = new ThreadLocal<>();

    @Inject(
            method = "manualApplicationRecipesApplyInWorld(Lnet/minecraftforge/event/entity/player/PlayerInteractEvent$RightClickBlock;)V",
            at = @At("HEAD"))
    private static void cpt$manualApplicationEnter(
            net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event,
            CallbackInfo callback) {
        CPT$EVENT.set(event);
    }

    @Redirect(
            method = "manualApplicationRecipesApplyInWorld(Lnet/minecraftforge/event/entity/player/PlayerInteractEvent$RightClickBlock;)V",
            at = @At(value = "INVOKE", target =
                    "Lcom/simibubi/create/content/kinetics/deployer/ManualApplicationRecipe;transformBlock(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState cpt$manualApplicationTransform(ManualApplicationRecipe recipe,
                                                              BlockState inputState) {
        CPT$INVOCATION.remove();
        CreateHook hook = CreateHook.active();
        if (hook == null || inputState.isAir() || inputState.getBlock().asItem() == net.minecraft.world.item.Items.AIR) {
            return recipe.transformBlock(inputState);
        }

        var event = CPT$EVENT.get();
        Level level = event == null ? null : event.getLevel();
        ItemStack input = inputState.getBlock().asItem() == net.minecraft.world.item.Items.AIR
                ? ItemStack.EMPTY
                : level instanceof ServerLevel serverLevel
                ? PlacedProcessData.get(serverLevel).get(event.getPos(), inputState.getBlock().asItem())
                : ItemStack.EMPTY;
        if (input.isEmpty()) {
            input = new ItemStack(inputState.getBlock().asItem());
        }
        ProcessingDecision decision = level == null
                ? hook.handleFinalProcessing(recipe, input, recipe.getRollableResults(), com.simibubi.create.Create.RANDOM)
                : hook.handleFinalProcessing(level, recipe, input, recipe.getRollableResults(),
                        com.simibubi.create.Create.RANDOM, event == null ? null : event.getPos(), "create:manual_application");
        if (decision.status() == ProcessingDecision.Status.DISABLED
                || decision.status() == ProcessingDecision.Status.UNAVAILABLE) {
            return recipe.transformBlock(inputState);
        }
        CPT$INVOCATION.set(new Invocation(decision, event, input));

        if (decision.status() == ProcessingDecision.Status.MISS && decision.returnsInput()) {
            return inputState;
        }
        if (decision.status() == ProcessingDecision.Status.FAILURE && decision.returnsInput()
                && !decision.outputs().isEmpty()
                && decision.outputs().get(0).getItem() instanceof BlockItem blockItem) {
            if (blockItem.getBlock() == inputState.getBlock()) return inputState;
            return BlockHelper.copyProperties(inputState, blockItem.getBlock().defaultBlockState());
        }
        if (decision.status() != ProcessingDecision.Status.SUCCESS || decision.outputs().isEmpty()) {
            return Blocks.AIR.defaultBlockState();
        }
        ItemStack selected = decision.outputs().get(0);
        if (!(selected.getItem() instanceof BlockItem blockItem)) {
            return Blocks.AIR.defaultBlockState();
        }
        return BlockHelper.copyProperties(inputState, blockItem.getBlock().defaultBlockState());
    }

    @Redirect(
            method = "manualApplicationRecipesApplyInWorld(Lnet/minecraftforge/event/entity/player/PlayerInteractEvent$RightClickBlock;)V",
            at = @At(value = "INVOKE", target =
                    "Lcom/simibubi/create/content/kinetics/deployer/ManualApplicationRecipe;rollResults()Ljava/util/List;"))
    private static List<ItemStack> cpt$manualApplicationResults(ManualApplicationRecipe recipe) {
        Invocation invocation = CPT$INVOCATION.get();
        if (invocation == null) {
            return recipe.rollResults();
        }
        if (invocation.event() != null && invocation.event().getLevel() instanceof ServerLevel level) {
            PlacedProcessData placed = PlacedProcessData.get(level);
            if (invocation.decision().status() == ProcessingDecision.Status.SUCCESS
                    || !invocation.decision().returnsInput()
                    || invocation.decision().outputs().isEmpty()
                    || !(invocation.decision().outputs().get(0).getItem() instanceof BlockItem)) {
                placed.remove(invocation.event().getPos());
            } else if (!invocation.decision().outputs().isEmpty()) {
                placed.put(invocation.event().getPos(), invocation.decision().outputs().get(0));
            }
        }
        if (invocation.decision().status() == ProcessingDecision.Status.SUCCESS
                && !invocation.decision().outputs().isEmpty()
                && invocation.decision().outputs().get(0).getItem() instanceof BlockItem) {
            // 已选中的方块已由 transformBlock 放置，不要再将其作为物品掉落。
            return List.of();
        }
        if (invocation.decision().status() == ProcessingDecision.Status.FAILURE
                && invocation.decision().returnsInput()
                && !invocation.decision().outputs().isEmpty()
                && invocation.decision().outputs().get(0).getItem() instanceof BlockItem) {
            return List.of();
        }
        if (invocation.decision().status() == ProcessingDecision.Status.MISS
                && invocation.decision().returnsInput()) {
            // 未命中次数已保存在原坐标；原方块仍留在世界中，不能再掉落一份副本。
            return List.of();
        }
        return CreateOutputBridge.resolve(
                List.of(), invocation.decision().status(), invocation.decision().outputs());
    }

    @Inject(
            method = "manualApplicationRecipesApplyInWorld(Lnet/minecraftforge/event/entity/player/PlayerInteractEvent$RightClickBlock;)V",
            at = @At("RETURN"))
    private static void cpt$manualApplicationExit(
            net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event,
            CallbackInfo callback) {
        CPT$INVOCATION.remove();
        CPT$EVENT.remove();
    }

    @Unique
    private static void cpt$clearManualApplicationContext() {
        CPT$INVOCATION.remove();
    }

    @Unique
    private record Invocation(ProcessingDecision decision,
                              net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event,
                              ItemStack input) {
    }
}
