package com.pycoder.createprobabilitytuning.create;

import com.pycoder.createprobabilitytuning.recipe.ProcessingDecision;
import com.pycoder.createprobabilitytuning.recipe.RecipeContext;
import com.pycoder.createprobabilitytuning.recipe.RecipeIndex;
import com.pycoder.createprobabilitytuning.recipe.RecipeOverride;
import com.pycoder.createprobabilitytuning.api.FailureAction;
import com.pycoder.createprobabilitytuning.api.FailureContext;
import com.pycoder.createprobabilitytuning.api.FailureHandlers;
import com.pycoder.createprobabilitytuning.api.FailureResult;
import com.pycoder.createprobabilitytuning.nbt.ProcessData;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import java.util.Random;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/** 与版本相关的 Create 适配器；具体回调接线有意集中在此处。 */
public final class CreateHook {
    private static volatile CreateHook active;
    private final RecipeOverride override = new RecipeOverride();
    private volatile RecipeIndex index = new RecipeIndex(java.util.Map.of());
    private volatile RecipeIndex jeiIndex = new RecipeIndex(java.util.Map.of());
    private volatile ProcessingDecision lastDecision;
    private final Map<ProcessingOutput, Float> jeiChances = new IdentityHashMap<>();
    private volatile Map<String, Float> jeiChanceSignatures = Map.of();

    public CreateHook() {
        active = this;
    }

    public static CreateHook active() {
        return active;
    }

    public ProcessingDecision handleFinalProcessing(ResourceLocation recipeId, ItemStack input,
                                                     List<ProcessingOutput> outputs, Random random) {
        return index.find(recipeId)
                .map(context -> evaluate(context, outputs, input, random, null, null, "unknown"))
                .orElseGet(() -> new ProcessingDecision(ProcessingDecision.Status.DISABLED, input, List.of()));
    }

    /** 处理 Create 的直接加工路径；此路径只能取得配方对象。 */
    public ProcessingDecision handleFinalProcessing(Recipe<?> recipe, ItemStack input,
                                                     List<ProcessingOutput> outputs, Random random) {
        ProcessingDecision decision = contextForFinalProcessing(recipe, input)
            .map(context -> evaluate(context, outputs, input, random, null, null, "unknown"))
                .orElseGet(() -> new ProcessingDecision(ProcessingDecision.Status.DISABLED, input, List.of()));
        lastDecision = decision;
        return decision;
    }

    public ProcessingDecision handleFinalProcessing(Level level, Recipe<?> recipe, ItemStack input,
                                                     List<ProcessingOutput> outputs, Random random) {
        return handleFinalProcessing(level, recipe, input, outputs, random, null, "unknown");
    }

    public ProcessingDecision handleFinalProcessing(Level level, Recipe<?> recipe, ItemStack input,
                                                      List<ProcessingOutput> outputs, Random random,
                                                      net.minecraft.core.BlockPos position, String machineType) {
        if (level != null && CreateSequenceSupport.isConfiguredStep(index, recipe)
                && !SequencedAssemblyData.has(input)) {
            CreateSequenceSupport.captureOrigin(index, recipe, input, level.registryAccess());
        }
        ProcessingDecision decision = contextForFinalProcessing(recipe, input)
                .map(context -> evaluate(context, outputs, input, random, level, position, machineType))
                .orElseGet(() -> new ProcessingDecision(ProcessingDecision.Status.DISABLED, input, List.of()));
        lastDecision = decision;
        return decision;
    }

    /** 处理 Create 在最后一个序列步骤后于内部执行的结果抽取。 */
    public Optional<ItemStack> handleSequencedFinalOutput(ResourceLocation recipeId,
                                                          SequencedAssemblyRecipe recipe,
                                                          ItemStack input,
                                                          Random random) {
        Optional<RecipeContext> context = index.find(recipeId);
        if (context.isEmpty()) {
            return Optional.empty();
        }
        ProcessingDecision decision = override.evaluateSequenced(
                recipeId, context.get().rule(), recipe.resultPool, input, random,
                recipe.getIngredient()::test);
        decision = applyFailureHandler(context.get(), decision, null, null, "create:sequenced_assembly");
        lastDecision = decision;
        if (decision.status() == ProcessingDecision.Status.SUCCESS) {
            return Optional.of(decision.outputs().isEmpty()
                    ? ItemStack.EMPTY
                    : decision.outputs().get(0));
        }
        if (decision.status() == ProcessingDecision.Status.MISS && decision.returnsInput()) {
            return Optional.of(CreateSequenceSupport.restoreInput(recipe, input, decision).outputs().get(0));
        }
        if (decision.status() == ProcessingDecision.Status.FAILURE && decision.returnsInput()) {
            return decision.outputs().stream().findFirst();
        }
        return Optional.of(ItemStack.EMPTY);
    }

    /**
     * 当 Create 通过 RecipeApplier 到达序列最后一步、而未先调用 SequencedAssemblyRecipe.advance 时进行处理。
     */
    public Optional<ItemStack> handleSequencedFinalOutput(ResourceLocation recipeId,
                                                           ItemStack input,
                                                           Random random) {
        return handleSequencedFinalOutput(recipeId, input, random, null);
    }

    public Optional<ItemStack> handleSequencedFinalOutput(ResourceLocation recipeId,
                                                           ItemStack input,
                                                           Random random,
                                                           net.minecraft.core.RegistryAccess registries) {
        return index.find(recipeId)
                .filter(context -> context.recipe() instanceof SequencedAssemblyRecipe)
                .map(context -> handleSequencedFinalOutput(recipeId,
                        (SequencedAssemblyRecipe) context.recipe(), input, random, registries))
                .orElseGet(Optional::empty);
    }

    private Optional<ItemStack> handleSequencedFinalOutput(ResourceLocation recipeId,
                                                           SequencedAssemblyRecipe recipe,
                                                           ItemStack input,
                                                           Random random,
                                                           net.minecraft.core.RegistryAccess registries) {
        Optional<RecipeContext> context = index.find(recipeId);
        if (context.isEmpty()) return Optional.empty();
        ProcessingDecision decision = override.evaluateSequenced(recipeId, context.get().rule(),
                recipe.resultPool, input, random, recipe.getIngredient()::test);
        decision = applyFailureHandler(context.get(), decision, null, null, "create:sequenced_assembly");
        lastDecision = decision;
        if (decision.status() == ProcessingDecision.Status.SUCCESS) {
            return Optional.of(decision.outputs().isEmpty() ? ItemStack.EMPTY : decision.outputs().get(0));
        }
        if (decision.status() == ProcessingDecision.Status.MISS && decision.returnsInput()) {
            ProcessingDecision restored = CreateSequenceSupport.restoreInput(recipe, input, decision,
                    recipeId, registries);
            return restored.outputs().isEmpty() ? Optional.of(ItemStack.EMPTY)
                    : Optional.of(restored.outputs().get(0));
        }
        if (decision.status() == ProcessingDecision.Status.FAILURE && decision.returnsInput()) {
            return decision.outputs().stream().findFirst();
        }
        return Optional.of(ItemStack.EMPTY);
    }

    public void replaceIndex(RecipeIndex newIndex) {
        index = newIndex;
    }

    public void replaceJeiIndex(RecipeIndex newIndex) {
        jeiIndex = newIndex;
    }

    public List<RecipeContext> configuredContexts() {
        return List.copyOf(index.byId().values());
    }

    public List<RecipeContext> configuredJeiContexts() {
        return List.copyOf(jeiIndex.byId().values());
    }

    public synchronized void replaceJeiChances(Map<ProcessingOutput, Float> chances) {
        jeiChances.clear();
        jeiChances.putAll(chances);
        Map<String, Float> signatures = new java.util.HashMap<>();
        chances.forEach((output, chance) -> signatures.put(outputSignature(output), chance));
        jeiChanceSignatures = Map.copyOf(signatures);
    }

    public synchronized float configuredChance(ProcessingOutput output, float fallback) {
        Float identityMatch = jeiChances.get(output);
        if (identityMatch != null) return identityMatch;
        return jeiChanceSignatures.getOrDefault(outputSignature(output), fallback);
    }

    private static String outputSignature(ProcessingOutput output) {
        ItemStack stack = output.getStack();
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()) + "|"
                + stack.getCount() + "|" + stack.getTag() + "|" + Float.floatToIntBits(output.getChance());
    }

    public float configuredChance(Recipe<?> recipe, float fallback) {
        return matchingJeiContext(recipe)
                .map(context -> {
                    if (context.recipe() instanceof SequencedAssemblyRecipe sequenced) {
                        return (float) override.calculateWeightedChance(context.rule(), sequenced.resultPool,
                                sequenced.getIngredient()::test, sequenced.resultPool.get(0), 0);
                    }
                    if (context.recipe() instanceof ProcessingRecipe<?> processing
                            && !processing.getRollableResults().isEmpty()) {
                        ProcessingOutput main = processing.getRollableResults().get(0);
                        return (float) override.calculateIndependentChance(context.rule(), main, 0);
                    }
                    return fallback;
                })
                .orElse(fallback);
    }

    public float configuredChance(Recipe<?> recipe, ProcessingOutput output, float fallback) {
        return matchingJeiContext(recipe)
                .map(context -> {
                    if (context.recipe() instanceof ProcessingRecipe<?> processing) {
                        return (float) override.calculateIndependentChance(context.rule(), output, 0);
                    }
                    return fallback;
                })
                .orElse(fallback);
    }

    /**
     * 在 Create 的实际流程提取输入前捕获并计算输入状态。
     * 模拟流程绝不能修改输入或失败历史记录。
     */
    public ProcessingDecision prepareBasinDecision(BasinBlockEntity basin, Recipe<?> recipe) {
        if (!(recipe instanceof ProcessingRecipe<?> processingRecipe)) {
            return null;
        }
        for (ItemStack input : basinInputs(basin, processingRecipe)) {
            Optional<RecipeContext> context =
                    contextForFinalProcessing(recipe, input);
            if (context.isPresent()) {
                ProcessingDecision decision = evaluate(context.get(), processingRecipe.getRollableResults(), input,
                        asJavaRandom(basin.getLevel().random), basin.getLevel(), basin.getBlockPos(), "create:basin");
                lastDecision = decision;
                return decision;
            }
        }
        return null;
    }

    private Optional<RecipeContext> matchingContext(Recipe<?> recipe) {
        return index.findByRecipe(recipe);
    }

    private Optional<RecipeContext> matchingJeiContext(Recipe<?> recipe) {
        return jeiIndex.findByRecipe(recipe);
    }

    private Optional<RecipeContext> contextForFinalProcessing(
            Recipe<?> recipe, ItemStack input) {
        return CreateSequenceSupport.isConfiguredStep(index, recipe)
                ? Optional.empty() : matchingContext(recipe);
    }

    public ProcessingDecision lastDecision() {
        return lastDecision;
    }

    private ProcessingDecision evaluate(RecipeContext context, List<ProcessingOutput> outputs,
                                        ItemStack input, Random random) {
        return evaluate(context, outputs, input, random, null, null, "unknown");
    }

    private ProcessingDecision evaluate(RecipeContext context, List<ProcessingOutput> outputs,
                                        ItemStack input, Random random, Level level,
                                        net.minecraft.core.BlockPos position, String machineType) {
        ProcessingDecision decision = override.evaluate(context.recipeId(), context.rule(), outputs, input, random,
                context.recipe() instanceof ProcessingRecipe<?> processing
                        ? ingredientFallback(processing)
                        : stack -> stack.is(input.getItem()));
        decision = applyFailureHandler(context, decision, level, position, machineType);
        return CreateSequenceSupport.restoreInput(context.recipe(), input, decision, context.recipeId(),
                level == null ? null : level.registryAccess());
    }

    private ProcessingDecision applyFailureHandler(RecipeContext context, ProcessingDecision decision,
                                                    Level level, net.minecraft.core.BlockPos position,
                                                    String machineType) {
        if (decision.status() != ProcessingDecision.Status.FAILURE) return decision;
        ItemStack failedInput = decision.input().isEmpty() ? ItemStack.EMPTY : decision.input().copyWithCount(1);
        int attempts = ProcessData.readAttempts(failedInput, context.recipeId());
        int attempt = attempts == Integer.MAX_VALUE ? Integer.MAX_VALUE : attempts + 1;
        FailureContext failureContext = new FailureContext(context.recipeId(), failedInput, attempt,
                machineType, level, position);
        ProcessingDecision original = decision;
        return FailureHandlers.dispatch(context.recipeId(), context.rule().failureHandler(), failureContext)
                .map(result -> switch (result.action()) {
                    case CONSUME -> original;
                    case RETAIN -> new ProcessingDecision(ProcessingDecision.Status.FAILURE, failedInput,
                            List.of(failedInput.copy()), true);
                    case REPLACE -> new ProcessingDecision(ProcessingDecision.Status.FAILURE, failedInput,
                            List.of(result.input()), true);
                })
                .orElse(decision);
    }

    private static Random asJavaRandom(RandomSource source) {
        return new Random() {
            @Override
            public double nextDouble() {
                return source.nextDouble();
            }
        };
    }

    private static Predicate<ItemStack> ingredientFallback(ProcessingRecipe<?> recipe) {
        return stack -> recipe.getIngredients().stream().anyMatch(ingredient -> ingredient.test(stack));
    }

    private static List<ItemStack> basinInputs(BasinBlockEntity basin, ProcessingRecipe<?> recipe) {
        List<ItemStack> inputs = new java.util.ArrayList<>();
        for (int slot = 0; slot < basin.getInputInventory().getSlots(); slot++) {
            ItemStack stack = basin.getInputInventory().getStackInSlot(slot);
            if (!stack.isEmpty() && (recipe.getIngredients().isEmpty()
                    || recipe.getIngredients().get(0).test(stack))) {
                inputs.add(stack);
            }
        }
        return inputs;
    }
}
