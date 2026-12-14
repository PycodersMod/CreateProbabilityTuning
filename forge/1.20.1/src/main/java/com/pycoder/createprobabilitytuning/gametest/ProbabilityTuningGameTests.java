package com.pycoder.createprobabilitytuning.gametest;

import com.pycoder.createprobabilitytuning.CreateProbabilityTuning;
import com.pycoder.createprobabilitytuning.create.CreateHook;
import com.pycoder.createprobabilitytuning.config.RecipeRule;
import com.pycoder.createprobabilitytuning.config.ModConfig;
import com.pycoder.createprobabilitytuning.recipe.RecipeContext;
import com.pycoder.createprobabilitytuning.recipe.RecipeIndex;
import com.pycoder.createprobabilitytuning.recipe.RecipeScanner;
import com.pycoder.createprobabilitytuning.recipe.RecipeOverride;
import com.pycoder.createprobabilitytuning.nbt.ProcessData;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.foundation.recipe.RecipeApplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.world.item.Items;
import java.util.Random;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import com.simibubi.create.content.kinetics.deployer.ManualApplicationRecipe;

import java.util.List;
import java.util.Map;

@GameTestHolder(CreateProbabilityTuning.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ProbabilityTuningGameTests {
    private ProbabilityTuningGameTests() {
    }

    @GameTest(template = "gametest/processing/brass_mixing", templateNamespace = CreateProbabilityTuning.MOD_ID)
    public static void processDataFailureHistory(GameTestHelper helper) {
        try {
            Class<?> basinRecipe = Class.forName("com.simibubi.create.content.processing.basin.BasinRecipe");
            boolean mixinApplied = java.util.Arrays.stream(basinRecipe.getDeclaredMethods())
                    .anyMatch(method -> method.getName().contains("cpt$acceptOutputs"));
            if (!mixinApplied) {
                helper.fail("BasinRecipe Mixin bridge method was not applied");
                return;
            }
        } catch (Throwable error) {
            helper.fail("BasinRecipe Mixin target failed to load: " + error);
            return;
        }
        CompoundTag root = new CompoundTag();
        ProcessData.withFailure(root);
        ProcessData.withFailure(root);
        if (ProcessData.readAttempts(root) != 2) {
            helper.fail("Expected two recorded failures");
            return;
        }
        ProcessData.clear(root);
        if (ProcessData.hasAttempts(root)) {
            helper.fail("Expected successful processing to clear attempts");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/processing/brass_mixing", templateNamespace = CreateProbabilityTuning.MOD_ID)
    public static void manualApplicationProbabilityMixinIsLoaded(GameTestHelper helper) {
        try {
            Class<?> recipeClass = Class.forName(
                    "com.simibubi.create.content.kinetics.deployer.ManualApplicationRecipe");
            boolean loaded = java.util.Arrays.stream(recipeClass.getDeclaredMethods())
                    .anyMatch(method -> method.getName().contains("cpt$manualApplication"));
            if (!loaded) {
                helper.fail("ManualApplicationRecipe probability bridge was not applied");
                return;
            }
            helper.succeed();
        } catch (Throwable error) {
            helper.fail("ManualApplicationRecipe Mixin target failed to load: " + error);
        }
    }

    @GameTest(template = "gametest/processing/brass_mixing", templateNamespace = CreateProbabilityTuning.MOD_ID)
    public static void manualApplicationFailureReturnsTaggedBlockItem(GameTestHelper helper) {
        try {
            var recipeId = new net.minecraft.resources.ResourceLocation(
                    "create:item_application/andesite_casing_from_log");
            var recipe = helper.getLevel().getRecipeManager().byKey(recipeId)
                    .map(foundRecipe -> foundRecipe)
                    .filter(ManualApplicationRecipe.class::isInstance)
                    .map(ManualApplicationRecipe.class::cast)
                    .orElseThrow(() -> new IllegalStateException("Andesite casing manual recipe not found"));
            CreateHook.active().replaceIndex(new RecipeIndex(Map.of(recipeId,
                    new RecipeContext(recipeId, recipe,
                            new RecipeRule(true, 0.0, RecipeRule.LegacyMode.CONTINUOUS, List.of(), "exp(n)/150")))));
            var pos = helper.absolutePos(new BlockPos(2, 1, 2));
            helper.getLevel().setBlock(pos, Blocks.STRIPPED_OAK_LOG.defaultBlockState(), 3);
            Player player = helper.makeMockPlayer();
            ItemStack applicationItem = recipe.getIngredients().get(1).getItems()[0].copy();
            player.setItemInHand(InteractionHand.MAIN_HAND, applicationItem);
            BlockHitResult hit = new BlockHitResult(
                    Vec3.atCenterOf(pos), Direction.UP, pos, false);
            var event = new PlayerInteractEvent.RightClickBlock(
                    player, InteractionHand.MAIN_HAND, pos, hit);
            ManualApplicationRecipe.manualApplicationRecipesApplyInWorld(event);

            if (!helper.getLevel().getBlockState(pos).is(Blocks.STRIPPED_OAK_LOG)) {
                helper.fail("A failed manual application must keep the source block in place");
                return;
            }
            ItemStack stored = com.pycoder.createprobabilitytuning.nbt.PlacedProcessData.get(
                    (net.minecraft.server.level.ServerLevel) helper.getLevel())
                    .get(pos, Blocks.STRIPPED_OAK_LOG.asItem());
            if (stored.isEmpty() || ProcessData.readAttempts(stored, recipeId) != 1) {
                helper.fail("Expected the placed stripped log to retain Attempts=1, stored=" + stored);
                return;
            }
            helper.succeed();
        } catch (Throwable error) {
            helper.fail("Manual application behavior test failed: " + error);
        }
    }

    @GameTest(template = "gametest/processing/brass_mixing", templateNamespace = CreateProbabilityTuning.MOD_ID)
    public static void recipeIndexLifecycle(GameTestHelper helper) {
        var recipeManager = helper.getLevel().getRecipeManager();
        var existing = "create:mixing/brass_ingot";
        var missing = "create:mixing/definitely_missing_for_game_test";
        var rule = new RecipeRule(true, 0.5, RecipeRule.LegacyMode.DISCRETE, List.of(0.0), "");
        var scanner = new RecipeScanner();
        var first = scanner.scan(recipeManager, new ModConfig(Map.of(existing, rule, missing, rule), List.of()));
        var existingId = new net.minecraft.resources.ResourceLocation(existing);
        var missingId = new net.minecraft.resources.ResourceLocation(missing);
        if (first.find(existingId).isEmpty() || first.find(missingId).isPresent()) {
            helper.fail("Recipe scan did not separate existing and missing Recipe IDs");
            return;
        }
        var second = scanner.scan(recipeManager, new ModConfig(Map.of(missing, rule), List.of()));
        if (second.find(existingId).isPresent() || second.find(missingId).isPresent()
                || !second.byId().isEmpty()) {
            helper.fail("Recipe reload scan retained stale or missing Recipe entries");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/processing/brass_mixing", templateNamespace = CreateProbabilityTuning.MOD_ID,
            timeoutTicks = 160)
    public static void brassMixingCapturesFailureBeforeExtraction(GameTestHelper helper) {
        helper.runAtTickTime(20, () -> {
            BasinBlockEntity basin = null;
            for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 8, 8, 8)) {
                var blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
                if (blockEntity instanceof BasinBlockEntity found) {
                    basin = found;
                    break;
                }
            }
            if (basin == null) {
                helper.fail("No BasinBlockEntity found in brass mixing structure");
                return;
            }
            var burnerPos = basin.getBlockPos().below();
            helper.getLevel().setBlock(burnerPos,
                    com.simibubi.create.AllBlocks.BLAZE_BURNER.getDefaultState()
                            .setValue(com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HEAT_LEVEL,
                                    com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel.KINDLED),
                    3);
            var recipe = helper.getLevel().getRecipeManager()
                    .byKey(new net.minecraft.resources.ResourceLocation("create:mixing/brass_ingot"))
                    .orElseThrow();
            var recipeId = new net.minecraft.resources.ResourceLocation("create:mixing/brass_ingot");
            CreateHook.active().replaceIndex(new RecipeIndex(Map.of(recipeId, new RecipeContext(recipeId, recipe,
                    new RecipeRule(true, 0.0, RecipeRule.LegacyMode.DISCRETE, List.of(0.0), "")) )));
            if (!insertIngredients(basin, recipe)) {
                helper.fail("Could not insert first ingredient set into Basin input inventory");
                return;
            }
            if (!BasinRecipe.apply(basin, recipe)) {
                helper.fail("Create BasinRecipe.apply returned false");
                return;
            }
            var decision = CreateHook.active().lastDecision();
            if (decision == null || decision.status() != com.pycoder.createprobabilitytuning.recipe.ProcessingDecision.Status.MISS
                    || com.pycoder.createprobabilitytuning.nbt.ProcessData.readAttempts(decision.input(), recipeId) != 1) {
                helper.fail("Expected first direct Create failure with Attempts=1, got " + decision);
                return;
            }
            if (decision.outputs().isEmpty() || ProcessData.readAttempts(decision.outputs().get(0), recipeId) != 1) {
                helper.fail("Expected Basin failure output to retain Attempts=1, got " + decision.outputs());
                return;
            }
            helper.succeed();
        });
    }

    @GameTest(template = "gametest/processing/brass_mixing", templateNamespace = CreateProbabilityTuning.MOD_ID,
            timeoutTicks = 160)
    public static void sequencedAssemblyEvaluatesFinalStepOnce(GameTestHelper helper) {
        // CreateHook 是进程级适配器；此集成测试会修改状态，
        // 因此应在其他会替换其测试索引的用例完成后运行。
        helper.runAtTickTime(40, () -> {
            var parentId = new net.minecraft.resources.ResourceLocation("create:sequenced_assembly/precision_mechanism");
            var parent = helper.getLevel().getRecipeManager().byKey(parentId)
                    .map(recipe -> recipe)
                    .filter(SequencedAssemblyRecipe.class::isInstance)
                    .map(SequencedAssemblyRecipe.class::cast)
                    .orElseThrow();
            int finalStep = parent.getLoops() * parent.getSequence().size() - 1;
            var input = parent.getTransitionalItem().copyWithCount(2);
            com.pycoder.createprobabilitytuning.create.SequencedAssemblyData.set(input, parentId, finalStep,
                    (float) finalStep / (parent.getLoops() * parent.getSequence().size()));
            var stepRecipe = parent.getSequence().get(finalStep % parent.getSequence().size()).getRecipe();
            CreateHook.active().replaceIndex(new RecipeIndex(Map.of(parentId, new RecipeContext(parentId, parent,
                    new RecipeRule(true, 0.0, RecipeRule.LegacyMode.DISCRETE, List.of(0.0), "")) )));
            com.simibubi.create.content.processing.recipe.ProcessingRecipe<?> forced =
                    (com.simibubi.create.content.processing.recipe.ProcessingRecipe<?>) SequencedAssemblyRecipe.getRecipe(helper.getLevel(), input,
                            (net.minecraft.world.item.crafting.RecipeType) stepRecipe.getType(),
                            (Class) com.simibubi.create.content.processing.recipe.ProcessingRecipe.class).orElse(null);
            if (forced == null) {
                helper.fail("Create did not resolve the final Sequenced Assembly step");
                return;
            }
            var outputs = forced.rollResults(forced.getRollableResults());
            if (outputs.size() != 1 || !parent.getIngredient().test(outputs.get(0))
                    || com.pycoder.createprobabilitytuning.create.SequencedAssemblyData.has(outputs.get(0))
                    || ProcessData.readAttempts(outputs.get(0), parentId) != 1) {
                helper.fail("Expected final-step failure to return parent ingredient with Attempts=1, outputs=" + outputs);
                return;
            }
            input = parent.getTransitionalItem().copyWithCount(1);
            com.pycoder.createprobabilitytuning.create.SequencedAssemblyData.set(input, parentId, finalStep,
                    (float) finalStep / (parent.getLoops() * parent.getSequence().size()));
            List<ItemStack> appliedOutputs = RecipeApplier.applyRecipeOn(
                    helper.getLevel(), input, forced, false);
            if (appliedOutputs.size() != 1 || !parent.getIngredient().test(appliedOutputs.get(0))
                    || ProcessData.readAttempts(appliedOutputs.get(0), parentId) != 1) {
                helper.fail("Expected RecipeApplier final-step failure to preserve Attempts=1, outputs=" + appliedOutputs);
                return;
            }
            ItemStack previousFailure = outputs.get(0);
            for (int expectedAttempts = 2; expectedAttempts <= 3; expectedAttempts++) {
                input = parent.getTransitionalItem().copyWithCount(1);
                ProcessData.copyModData(previousFailure, input);
                com.pycoder.createprobabilitytuning.create.SequencedAssemblyData.set(input, parentId, finalStep,
                    (float) finalStep / (parent.getLoops() * parent.getSequence().size()));
                CreateHook.active().replaceIndex(new RecipeIndex(Map.of(parentId, new RecipeContext(parentId, parent,
                        new RecipeRule(true, 0.0, RecipeRule.LegacyMode.DISCRETE, List.of(0.0), "")) )));
                forced = (com.simibubi.create.content.processing.recipe.ProcessingRecipe<?>) SequencedAssemblyRecipe.getRecipe(helper.getLevel(), input,
                        (net.minecraft.world.item.crafting.RecipeType) stepRecipe.getType(),
                        (Class) com.simibubi.create.content.processing.recipe.ProcessingRecipe.class).orElse(null);
                if (forced == null) {
                    helper.fail("Create did not resolve repeated final Sequenced Assembly failure " + expectedAttempts);
                    return;
                }
                outputs = forced.rollResults(forced.getRollableResults());
                if (outputs.size() != 1 || ProcessData.readAttempts(outputs.get(0), parentId) != expectedAttempts) {
                    helper.fail("Expected repeated final failure to preserve Attempts=" + expectedAttempts
                            + ", outputs=" + outputs);
                    return;
                }
                previousFailure = outputs.get(0);
            }
            CreateHook.active().replaceIndex(new RecipeIndex(Map.of(parentId, new RecipeContext(parentId, parent,
                    new RecipeRule(true, 1.0, RecipeRule.LegacyMode.DISCRETE, List.of(0.0), "")) )));
            input = parent.getTransitionalItem().copyWithCount(1);
            com.pycoder.createprobabilitytuning.create.SequencedAssemblyData.set(input, parentId, finalStep,
                    (float) finalStep / (parent.getLoops() * parent.getSequence().size()));
            forced = (com.simibubi.create.content.processing.recipe.ProcessingRecipe<?>) SequencedAssemblyRecipe.getRecipe(helper.getLevel(), input,
                    (net.minecraft.world.item.crafting.RecipeType) stepRecipe.getType(),
                    (Class) com.simibubi.create.content.processing.recipe.ProcessingRecipe.class).orElse(null);
            if (forced == null) {
                helper.fail("Create did not resolve the final Sequenced Assembly success step");
                return;
            }
            outputs = forced.rollResults(forced.getRollableResults());
            if (outputs.size() != 1 || parent.getIngredient().test(outputs.get(0))
                    || com.pycoder.createprobabilitytuning.create.SequencedAssemblyData.has(outputs.get(0))) {
                helper.fail("Expected successful sequence to select exactly one result-pool output, outputs=" + outputs);
                return;
            }
            helper.succeed();
        });
    }

    @GameTest(template = "gametest/processing/brass_mixing", templateNamespace = CreateProbabilityTuning.MOD_ID)
    public static void sequencedResultPoolUsesOneExclusiveOutcome(GameTestHelper helper) {
        helper.runAtTickTime(20, () -> {
            var override = new RecipeOverride();
            var mainAndZeroExtra = List.of(
                    new ProcessingOutput(new ItemStack(Items.COPPER_INGOT, 1), 1.0f),
                    new ProcessingOutput(new ItemStack(Items.IRON_NUGGET, 1), 0.0f));
            var success = override.evaluateSequenced(
                    null,
                    new RecipeRule(true, 1.0, RecipeRule.LegacyMode.DISCRETE, List.of(0.0), ""),
                    mainAndZeroExtra, Items.GOLD_INGOT.getDefaultInstance(), new Random(1L));
            if (success.status() != com.pycoder.createprobabilitytuning.recipe.ProcessingDecision.Status.SUCCESS
                    || success.outputs().size() != 1
                    || (!success.outputs().get(0).is(Items.COPPER_INGOT)
                    && !success.outputs().get(0).is(Items.IRON_NUGGET))) {
                helper.fail("Expected one exclusive eligible output, got " + success);
                return;
            }

            var mainAndGuaranteedExtra = List.of(
                    new ProcessingOutput(new ItemStack(Items.COPPER_INGOT, 1), 1.0f),
                    new ProcessingOutput(new ItemStack(Items.IRON_NUGGET, 1), 1.0f));
            var failure = override.evaluateSequenced(
                    null,
                    new RecipeRule(true, 0.0, RecipeRule.LegacyMode.DISCRETE, List.of(0.0), ""),
                    mainAndGuaranteedExtra, Items.GOLD_INGOT.getDefaultInstance(), new Random(1L));
            if (failure.status() != com.pycoder.createprobabilitytuning.recipe.ProcessingDecision.Status.MISS
                    || failure.outputs().size() != 1
                    || !failure.outputs().get(0).is(Items.GOLD_INGOT)
                    || ProcessData.readAttempts(failure.outputs().get(0)) != 1) {
                helper.fail("Expected CPT fallback instead of an independent extra output, got " + failure);
                return;
            }
            helper.succeed();
        });
    }

    @GameTest(template = "gametest/processing/brass_mixing", templateNamespace = CreateProbabilityTuning.MOD_ID)
    public static void normalProcessingSuccessKeepsEveryOriginalOutputAndCount(GameTestHelper helper) {
        helper.runAtTickTime(20, () -> {
            var outputs = List.of(
                    new ProcessingOutput(new ItemStack(Items.COPPER_INGOT, 2), 1.0f),
                    new ProcessingOutput(new ItemStack(Items.IRON_NUGGET, 3), 1.0f));
            var decision = new RecipeOverride().evaluate(
                    new RecipeRule(true, 1.0, RecipeRule.LegacyMode.DISCRETE, List.of(0.0), ""),
                    outputs, Items.GOLD_INGOT.getDefaultInstance(), new Random(1L));
            if (decision.status() != com.pycoder.createprobabilitytuning.recipe.ProcessingDecision.Status.SUCCESS
                    || decision.outputs().size() != 2
                    || decision.outputs().get(0).getCount() != 2
                    || decision.outputs().get(1).getCount() != 3) {
                helper.fail("Configured success must preserve all normal Create outputs and stack counts: " + decision);
                return;
            }
            helper.succeed();
        });
    }

    @GameTest(template = "gametest/processing/brass_mixing", templateNamespace = CreateProbabilityTuning.MOD_ID)
    public static void weightedPoolRenormalizesOriginalFallback(GameTestHelper helper) {
        helper.runAtTickTime(20, () -> {
            var override = new RecipeOverride();
            var main = new ProcessingOutput(new ItemStack(Items.DIAMOND, 1), 8.0f);
            var originalFallback = new ProcessingOutput(new ItemStack(Items.IRON_INGOT, 1), 1.0f);
            var byproduct = new ProcessingOutput(new ItemStack(Items.GOLD_NUGGET, 1), 1.0f);
            var outputs = List.of(main, originalFallback, byproduct);
            var rule = new RecipeRule(true, 0.5, RecipeRule.LegacyMode.DISCRETE, List.of(0.0), "");
            var fallback = (java.util.function.Predicate<ItemStack>) stack -> stack.is(Items.IRON_INGOT);
            double mainChance = override.calculateWeightedChance(rule, outputs, fallback, main, 0);
            double extraChance = override.calculateWeightedChance(rule, outputs, fallback, byproduct, 0);
            double fallbackChance = override.calculateWeightedFallbackChance(rule, outputs, fallback, 0);
            if (Math.abs(mainChance - 4.0 / 9.0) > 1.0e-6
                    || Math.abs(extraChance - 1.0 / 18.0) > 1.0e-6
                    || Math.abs(mainChance + extraChance + fallbackChance - 1.0) > 1.0e-6) {
                helper.fail("Weighted pool probabilities were not normalized: main=" + mainChance
                        + ", extra=" + extraChance + ", fallback=" + fallbackChance);
                return;
            }
            helper.succeed();
        });
    }

    @GameTest(template = "gametest/processing/brass_mixing", templateNamespace = CreateProbabilityTuning.MOD_ID)
    public static void directProcessingUsesConfiguredProbability(GameTestHelper helper) {
        helper.runAtTickTime(20, () -> {
            var recipeId = new net.minecraft.resources.ResourceLocation("create:pressing/iron_ingot");
            var recipe = helper.getLevel().getRecipeManager().byKey(recipeId)
                    .orElseThrow();
            ItemStack input = Items.IRON_INGOT.getDefaultInstance();
            CreateHook.active().replaceIndex(new RecipeIndex(Map.of(recipeId, new RecipeContext(recipeId, recipe,
                    new RecipeRule(true, 0.0, RecipeRule.LegacyMode.DISCRETE, List.of(0.0), "")) )));
            CreateHook.active().replaceJeiIndex(new RecipeIndex(Map.of()));

            List<ItemStack> outputs = RecipeApplier.applyRecipeOn(helper.getLevel(), input, recipe, false);
            if (outputs.size() != 1 || outputs.get(0).getCount() != 1
                    || !outputs.get(0).is(Items.IRON_INGOT)
                    || ProcessData.readAttempts(outputs.get(0), recipeId) != 1) {
                helper.fail("Expected direct Create processing to return retry iron ingot with Attempts=1, outputs="
                        + outputs + ", input=" + input);
                return;
            }
            helper.succeed();
        });
    }

    @GameTest(template = "gametest/processing/brass_mixing", templateNamespace = CreateProbabilityTuning.MOD_ID)
    public static void maxNConsumesFinalFailedAttempt(GameTestHelper helper) {
        helper.runAtTickTime(20, () -> {
            var recipeId = new net.minecraft.resources.ResourceLocation("create:pressing/iron_ingot");
            var recipe = helper.getLevel().getRecipeManager().byKey(recipeId).orElseThrow();
            ItemStack input = Items.IRON_INGOT.getDefaultInstance();
            CreateHook.active().replaceIndex(new RecipeIndex(Map.of(recipeId, new RecipeContext(recipeId, recipe,
                    new RecipeRule(true, 0.0, RecipeRule.LegacyMode.DISCRETE, List.of(0.0), "", 1)))));

            List<ItemStack> outputs = RecipeApplier.applyRecipeOn(helper.getLevel(), input, recipe, false);
            if (!outputs.isEmpty() || ProcessData.readAttempts(input, recipeId) != 0) {
                helper.fail("Expected max_n=1 to consume failed input without mutating source, outputs=" + outputs + ", input=" + input);
                return;
            }
            helper.succeed();
        });
    }

    @GameTest(template = "gametest/processing/brass_mixing", templateNamespace = CreateProbabilityTuning.MOD_ID)
    public static void batchProcessingDoesNotShareFailureHistory(GameTestHelper helper) {
        helper.runAtTickTime(20, () -> {
            var recipeId = new net.minecraft.resources.ResourceLocation("create:pressing/iron_ingot");
            var recipe = helper.getLevel().getRecipeManager().byKey(recipeId).orElseThrow();
            ItemStack input = Items.IRON_INGOT.getDefaultInstance();
            input.setCount(8);
            CreateHook.active().replaceIndex(new RecipeIndex(Map.of(recipeId, new RecipeContext(recipeId, recipe,
                    new RecipeRule(true, 0.0, RecipeRule.LegacyMode.DISCRETE, List.of(0.0), "")) )));

            List<ItemStack> outputs = RecipeApplier.applyRecipeOn(helper.getLevel(), input, recipe, false);
            if (outputs.size() != 1 || outputs.get(0).getCount() != 8
                    || ProcessData.readAttempts(outputs.get(0), recipeId) != 1
                    || ProcessData.readAttempts(input, recipeId) != 0) {
                helper.fail("Each batch item must independently return Attempts=1, outputs=" + outputs
                        + ", input=" + input);
                return;
            }
            helper.succeed();
        });
    }

    @GameTest(template = "gametest/processing/brass_mixing", templateNamespace = CreateProbabilityTuning.MOD_ID)
    public static void maxNSequencedBoundaries(GameTestHelper helper) {
        helper.runAtTickTime(20, () -> {
            var override = new RecipeOverride();
            var recipeId = new net.minecraft.resources.ResourceLocation("create:test_sequence_max_n");
            var pool = List.of(new ProcessingOutput(new ItemStack(Items.IRON_INGOT, 1), 1.0f));
            for (int maxN : new int[] {1, 2, 5, 7}) {
                var rule = new RecipeRule(true, 0.0, RecipeRule.LegacyMode.DISCRETE, List.of(0.0), "", maxN);
                ItemStack input = Items.GOLD_INGOT.getDefaultInstance();
                for (int attempt = 1; attempt <= maxN; attempt++) {
                    var decision = override.evaluateSequenced(recipeId, rule, pool, input,
                            new Random(attempt));
                    if (attempt < maxN) {
                        if (!decision.returnsInput() || decision.outputs().size() != 1) {
                            helper.fail("max_n=" + maxN + " consumed too early at attempt " + attempt);
                            return;
                        }
                        input = decision.outputs().get(0);
                        if (ProcessData.readAttempts(input, recipeId) != attempt) {
                            helper.fail("max_n=" + maxN + " lost attempt " + attempt);
                            return;
                        }
                    } else if (decision.returnsInput() || !decision.outputs().isEmpty()) {
                        helper.fail("max_n=" + maxN + " did not consume at attempt " + attempt);
                        return;
                    }
                }
            }
            helper.succeed();
        });
    }

    @GameTest(template = "gametest/processing/brass_mixing", templateNamespace = CreateProbabilityTuning.MOD_ID)
    public static void maxNFailureWithExtraConsumesWithoutIndependentByproduct(GameTestHelper helper) {
        helper.runAtTickTime(20, () -> {
            var outputs = List.of(
                    new ProcessingOutput(new ItemStack(Items.COPPER_INGOT, 1), 1.0f),
                    new ProcessingOutput(new ItemStack(Items.IRON_NUGGET, 1), 1.0f));
            var decision = new RecipeOverride().evaluate(
                    new RecipeRule(true, 0.0, RecipeRule.LegacyMode.DISCRETE, List.of(0.0), "", 1),
                    outputs, Items.GOLD_INGOT.getDefaultInstance(), new Random(1L));
            if (decision.returnsInput() || !decision.outputs().isEmpty()) {
                helper.fail("Terminal max_n failure must not emit an independent byproduct: " + decision);
                return;
            }
            helper.succeed();
        });
    }

    @GameTest(template = "gametest/processing/brass_mixing", templateNamespace = CreateProbabilityTuning.MOD_ID)
    public static void probabilityOverridePreservesSuccessMissAndFailureOutcomes(GameTestHelper helper) {
        helper.runAtTickTime(20, () -> {
            var override = new RecipeOverride();
            var recipeId = new net.minecraft.resources.ResourceLocation("create:test_probability_outcomes");
            var outputs = List.of(new ProcessingOutput(new ItemStack(Items.COPPER_INGOT, 1), 1.0f));

            var missRule = new RecipeRule(true,
                    new com.pycoder.createprobabilitytuning.config.ProbabilityCurve(0.0, List.of(0.0), ""),
                    new com.pycoder.createprobabilitytuning.config.ProbabilityCurve(0.0, List.of(0.0), ""), 0);
            ItemStack cleanInput = Items.IRON_INGOT.getDefaultInstance();
            var miss = override.evaluate(recipeId, missRule, outputs, cleanInput, new Random(1));
            if (miss.status() != com.pycoder.createprobabilitytuning.recipe.ProcessingDecision.Status.MISS
                    || !miss.returnsInput() || miss.outputs().size() != 1
                    || ProcessData.readAttempts(miss.outputs().get(0), recipeId) != 1
                    || cleanInput.getTag() != null) {
                helper.fail("q=0 must return a copied retry input with one recorded miss: " + miss);
                return;
            }

            var failureRule = new RecipeRule(true,
                    new com.pycoder.createprobabilitytuning.config.ProbabilityCurve(0.0, List.of(0.0), ""),
                    new com.pycoder.createprobabilitytuning.config.ProbabilityCurve(1.0, List.of(0.0), ""), 0);
            var failure = override.evaluate(recipeId, failureRule, outputs,
                    Items.IRON_INGOT.getDefaultInstance(), new Random(1));
            if (failure.status() != com.pycoder.createprobabilitytuning.recipe.ProcessingDecision.Status.FAILURE
                    || failure.returnsInput() || !failure.outputs().isEmpty()) {
                helper.fail("q=1 must consume input after an unsuccessful p roll: " + failure);
                return;
            }

            var successRule = new RecipeRule(true,
                    new com.pycoder.createprobabilitytuning.config.ProbabilityCurve(1.0, List.of(0.0), ""),
                    new com.pycoder.createprobabilitytuning.config.ProbabilityCurve(1.0, List.of(0.0), ""), 0);
            ItemStack priorFailure = Items.IRON_INGOT.getDefaultInstance();
            ProcessData.withFailure(priorFailure, recipeId);
            var success = override.evaluate(recipeId, successRule, outputs, priorFailure, new Random(1));
            if (success.status() != com.pycoder.createprobabilitytuning.recipe.ProcessingDecision.Status.SUCCESS
                    || success.outputs().size() != 1
                    || !success.outputs().get(0).is(Items.COPPER_INGOT)
                    || ProcessData.readAttempts(success.input(), recipeId) != 0) {
                helper.fail("p=1 must win before q and clear this recipe's history: " + success);
                return;
            }
            helper.succeed();
        });
    }

    private static BasinBlockEntity findBasin(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 8, 8, 8)) {
            var blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
            if (blockEntity instanceof BasinBlockEntity basin) {
                return basin;
            }
        }
        return null;
    }

    private static String insertSequencedIngredients(BasinBlockEntity basin,
                                                     net.minecraft.world.item.crafting.Recipe<?> recipe,
                                                     ItemStack transitional) {
        for (int slot = 0; slot < basin.getInputInventory().getSlots(); slot++) {
            basin.getInputInventory().setStackInSlot(slot, ItemStack.EMPTY);
        }
        int index = 0;
        for (var ingredient : recipe.getIngredients()) {
            ItemStack remaining = (index++ == 0 ? transitional : ingredient.getItems()[0].copyWithCount(2));
            int slot = index - 1;
            if (slot >= basin.getInputInventory().getSlots()) {
                return "not enough Basin input slots for ingredient=" + (index - 1);
            }
            basin.getInputInventory().setStackInSlot(slot, remaining);
            remaining = ItemStack.EMPTY;
            if (!remaining.isEmpty()) {
                return "ingredient=" + (index - 1) + ", item=" + remaining.getItem()
                        + ", count=" + remaining.getCount() + ", type=" + ingredient.getClass().getName();
            }
        }
        return null;
    }

    private static boolean insertIngredients(BasinBlockEntity basin, net.minecraft.world.item.crafting.Recipe<?> recipe) {
        return insertIngredients(basin, recipe, ItemStack.EMPTY);
    }

    private static boolean insertIngredients(BasinBlockEntity basin, net.minecraft.world.item.crafting.Recipe<?> recipe,
                                             ItemStack firstIngredient) {
        for (int slot = 0; slot < basin.getInputInventory().getSlots(); slot++) {
            basin.getInputInventory().setStackInSlot(slot, ItemStack.EMPTY);
        }
        int index = 0;
        for (var ingredient : recipe.getIngredients()) {
            ItemStack remaining = index++ == 0 && !firstIngredient.isEmpty()
                    ? firstIngredient.copy()
                    : ingredient.getItems()[0].copy();
            remaining.setCount(3);
            int slot = index - 1;
            if (slot >= basin.getInputInventory().getSlots()) {
                return false;
            }
            basin.getInputInventory().setStackInSlot(slot, remaining);
        }
        return true;
    }


    @GameTest(template = "gametest/processing/brass_mixing", templateNamespace = CreateProbabilityTuning.MOD_ID)
    public static void processDataPreventsStacking(GameTestHelper helper) {
        ItemStack stack = Items.IRON_INGOT.getDefaultInstance();
        if (!stack.isStackable()) {
            helper.fail("A clean iron ingot should be stackable");
            return;
        }
        var recipeId = new net.minecraft.resources.ResourceLocation("createprobabilitytuning", "stackability_test");
        ProcessData.withFailure(stack, recipeId);
        if (stack.isStackable()) {
            helper.fail("An item carrying CPT process data must not be stackable");
            return;
        }
        ProcessData.clear(stack, recipeId);
        if (!stack.isStackable()) {
            helper.fail("Clearing CPT process data should restore normal stackability");
            return;
        }
        helper.succeed();
    }
}
