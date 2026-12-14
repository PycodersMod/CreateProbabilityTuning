package com.pycoder.createprobabilitytuning.recipe;

import com.pycoder.createprobabilitytuning.config.RecipeRule;
import com.pycoder.createprobabilitytuning.nbt.ProcessData;
import com.pycoder.createprobabilitytuning.probability.ProbabilityMath;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import java.util.Random;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Create 专用适配边界；概率模块与 NBT 模块保持相互独立。 */
public final class RecipeOverride {
    public ProcessingDecision evaluate(RecipeContext context, ItemStack input, Random random) {
        if (!context.rule().enabled() || !(context.recipe() instanceof ProcessingRecipe<?> processingRecipe)) {
            return new ProcessingDecision(ProcessingDecision.Status.DISABLED, input, List.of());
        }
        List<ProcessingOutput> outputs = processingRecipe.getRollableResults();
        Predicate<ItemStack> fallback = stack -> processingRecipe.getIngredients().stream()
                .anyMatch(ingredient -> ingredient.test(stack));
        return evaluate(context.recipeId(), context.rule(), outputs, input, random, fallback);
    }

    public ProcessingDecision evaluate(RecipeRule rule, List<ProcessingOutput> outputs, ItemStack input, Random random) {
        return evaluate(null, rule, outputs, input, random);
    }

    public ProcessingDecision evaluate(ResourceLocation recipeId, RecipeRule rule, List<ProcessingOutput> outputs,
                                       ItemStack input, Random random) {
        return evaluate(recipeId, rule, outputs, input, random,
                stack -> stack.is(input.getItem()));
    }

    public ProcessingDecision evaluate(ResourceLocation recipeId, RecipeRule rule, List<ProcessingOutput> outputs,
                                       ItemStack input, Random random,
                                       Predicate<ItemStack> originalFallback) {
        return evaluate(recipeId, rule, outputs, input, random, originalFallback, false);
    }

    private ProcessingDecision evaluate(ResourceLocation recipeId, RecipeRule rule, List<ProcessingOutput> outputs,
                                        ItemStack input, Random random,
                                        Predicate<ItemStack> originalFallback, boolean exclusiveOutputPool) {
        if (!rule.enabled() || outputs.isEmpty()) {
            return new ProcessingDecision(ProcessingDecision.Status.DISABLED, input, List.of());
        }
        ItemStack snapshot = input.copyWithCount(1);
        int failures = recipeId == null ? ProcessData.readAttempts(snapshot) : ProcessData.readAttempts(snapshot, recipeId);
        final double chance;
        try {
            chance = configuredChance(rule, outputs, originalFallback, failures);
        } catch (RuntimeException exception) {
            return new ProcessingDecision(ProcessingDecision.Status.UNAVAILABLE, input, List.of(), false);
        }
        if (!Double.isFinite(chance)) {
            return new ProcessingDecision(ProcessingDecision.Status.UNAVAILABLE, input, List.of(), false);
        }
        if (eligibleWeight(outputs, originalFallback) <= 0.0) {
            return new ProcessingDecision(ProcessingDecision.Status.UNAVAILABLE, input, List.of(), false);
        }
        if (random.nextDouble() < chance) {
            List<ItemStack> rolledOutputs = exclusiveOutputPool
                    ? rollExclusiveOutput(outputs, originalFallback, random)
                    : rollIndependentOutputs(outputs, originalFallback);
            if (rolledOutputs == null) {
                return new ProcessingDecision(ProcessingDecision.Status.UNAVAILABLE, input, List.of(), false);
            }
            if (recipeId == null) {
                ProcessData.clear(snapshot);
            } else {
                ProcessData.clear(snapshot, recipeId);
            }
            return new ProcessingDecision(ProcessingDecision.Status.SUCCESS, snapshot, rolledOutputs);
        }

        double failureChance = rule.maxN() > 0 && (long) failures + 1 >= rule.maxN()
                ? 1.0 : calculateFailureChance(rule, failures);
        if (!Double.isFinite(failureChance)) {
            return new ProcessingDecision(ProcessingDecision.Status.UNAVAILABLE, input, List.of(), false);
        }
        if (random.nextDouble() < ProbabilityMath.clamp(failureChance, 0.0, 1.0)) {
            return new ProcessingDecision(ProcessingDecision.Status.FAILURE, snapshot, List.of(), false);
        }
        if (recipeId == null) {
            ProcessData.withFailure(snapshot);
        } else {
            ProcessData.withFailure(snapshot, recipeId);
        }
        return new ProcessingDecision(ProcessingDecision.Status.MISS, snapshot, List.of(snapshot.copy()), true);
    }

    /**
     * Create 的序列配方结果池是互斥加权池，与普通加工配方中彼此独立的主要/额外输出不同。
     */
    public ProcessingDecision evaluateSequenced(ResourceLocation recipeId, RecipeRule rule,
                                                 List<ProcessingOutput> resultPool, ItemStack input,
                                                 Random random) {
        return evaluateSequenced(recipeId, rule, resultPool, input, random,
                stack -> stack.is(input.getItem()));
    }

    public ProcessingDecision evaluateSequenced(ResourceLocation recipeId, RecipeRule rule,
                                                 List<ProcessingOutput> resultPool, ItemStack input,
                                                 Random random, Predicate<ItemStack> originalFallback) {
        if (!rule.enabled() || resultPool.isEmpty()) {
            return new ProcessingDecision(ProcessingDecision.Status.DISABLED, input, List.of());
        }
        return evaluate(recipeId, rule, resultPool, input, random, originalFallback, true);
    }

    public double calculateWeightedChance(RecipeRule rule, List<ProcessingOutput> outputs,
                                          Predicate<ItemStack> originalFallback,
                                          ProcessingOutput target, int attempts) {
        double eligibleWeight = eligibleWeight(outputs, originalFallback);
        if (eligibleWeight <= 0.0 || originalFallback.test(target.getStack())) {
            return 0.0;
        }
        return ProbabilityMath.clamp(calculateSuccessChance(rule, attempts), 0.0, 1.0)
                * Math.max(0.0f, target.getChance()) / eligibleWeight;
    }

    public double calculateWeightedFallbackChance(RecipeRule rule, List<ProcessingOutput> outputs,
                                                  Predicate<ItemStack> originalFallback, int attempts) {
        double success = ProbabilityMath.clamp(calculateSuccessChance(rule, attempts), 0.0, 1.0);
        double failure = rule.maxN() > 0 && (long) attempts + 1 >= rule.maxN()
                ? 1.0 : ProbabilityMath.clamp(calculateFailureChance(rule, attempts), 0.0, 1.0);
        return (1.0 - success) * (1.0 - failure);
    }

    /** 普通 Create 加工配方的各项结果独立投掷，配置成功率作为外层总闸门。 */
    public double calculateIndependentChance(RecipeRule rule, ProcessingOutput target, int attempts) {
        return ProbabilityMath.clamp(calculateSuccessChance(rule, attempts), 0.0, 1.0)
                * Math.max(0.0f, target.getChance());
    }

    private double configuredChance(RecipeRule rule, List<ProcessingOutput> outputs,
                                    Predicate<ItemStack> originalFallback, int attempts) {
        double eligibleWeight = eligibleWeight(outputs, originalFallback);
        if (eligibleWeight <= 0.0) {
            return 0.0;
        }
        return ProbabilityMath.clamp(calculateSuccessChance(rule, attempts), 0.0, 1.0);
    }

    private List<ItemStack> rollExclusiveOutput(List<ProcessingOutput> outputs,
                                                Predicate<ItemStack> originalFallback,
                                                Random random) {
        double total = eligibleWeight(outputs, originalFallback);
        if (total <= 0.0) {
            return null;
        }
        double roll = random.nextDouble() * total;
        ProcessingOutput last = null;
        for (ProcessingOutput output : outputs) {
            double weight = Math.max(0.0f, output.getChance());
            if (weight <= 0.0 || originalFallback.test(output.getStack())) {
                continue;
            }
            last = output;
            roll -= weight;
            if (roll < 0.0) {
                return List.of(output.getStack().copy());
            }
        }
        return last == null ? null : List.of(last.getStack().copy());
    }

    private List<ItemStack> rollIndependentOutputs(List<ProcessingOutput> outputs,
                                                   Predicate<ItemStack> originalFallback) {
        List<ItemStack> rolled = new ArrayList<>();
        for (ProcessingOutput output : outputs) {
            if (originalFallback.test(output.getStack())) {
                continue;
            }
            ItemStack stack = output.rollOutput();
            if (!stack.isEmpty()) {
                rolled.add(stack);
            }
        }
        return rolled;
    }

    private double eligibleWeight(List<ProcessingOutput> outputs, Predicate<ItemStack> originalFallback) {
        return outputs.stream()
                .filter(output -> !originalFallback.test(output.getStack()))
                .mapToDouble(output -> Math.max(0.0f, output.getChance()))
                .sum();
    }

    public double calculateSuccessChance(RecipeRule rule, int misses) {
        return rule.successProbability().calculate(misses);
    }

    public double calculateFailureChance(RecipeRule rule, int misses) {
        return rule.failureProbability().calculate(misses);
    }
}
