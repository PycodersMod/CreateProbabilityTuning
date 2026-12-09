package com.pycoder.createprobabilitytuning.recipe;

import com.pycoder.createprobabilitytuning.config.ProbabilityCurve;
import com.pycoder.createprobabilitytuning.config.RecipeRule;
import com.pycoder.createprobabilitytuning.nbt.ProcessData;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeOverrideTest {
    @BeforeAll
    static void bootstrapMinecraftRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private final RecipeOverride override = new RecipeOverride();
    private final List<ProcessingOutput> outputs = List.of(
            new ProcessingOutput(new ItemStack(Items.COPPER_INGOT, 1), 1.0f));
    private final ResourceLocation recipeId = new ResourceLocation("create", "test_probability");

    @Test
    void discreteSuccessCurveUsesSharedMissHistory() {
        RecipeRule rule = rule(curve(0.1, List.of(0.2, 0.3)), curve(0.0, List.of(0.0)), 0);
        assertEquals(0.6, override.calculateSuccessChance(rule, 2), 1.0e-12);
    }

    @Test
    void continuousCurvesSumFromOneThroughMisses() {
        RecipeRule rule = rule(curve(0.1, "0.05*n"), curve(0.2, "0.01*n"), 0);
        assertEquals(0.4, override.calculateSuccessChance(rule, 3), 1.0e-12);
        assertEquals(0.26, override.calculateFailureChance(rule, 3), 1.0e-12);
    }

    @Test
    void qZeroReturnsInputAndIncrementsHistoryAsMiss() {
        RecipeRule rule = rule(curve(0.0, List.of(0.0)), curve(0.0, List.of(0.0)), 0);
        ItemStack input = Items.IRON_INGOT.getDefaultInstance();
        ProcessingDecision decision = override.evaluate(recipeId, rule, outputs, input, new Random(1));
        assertEquals(ProcessingDecision.Status.MISS, decision.status());
        assertTrue(decision.returnsInput());
        assertEquals(1, ProcessData.readAttempts(decision.outputs().get(0), recipeId));
        assertTrue(input.getTag() == null, "evaluation must not mutate its input snapshot");
    }

    @Test
    void qOneConsumesInputAfterAnUnsuccessfulSuccessRoll() {
        RecipeRule rule = rule(curve(0.0, List.of(0.0)), curve(1.0, List.of(0.0)), 0);
        ProcessingDecision decision = override.evaluate(recipeId, rule, outputs,
                Items.IRON_INGOT.getDefaultInstance(), new Random(1));
        assertEquals(ProcessingDecision.Status.FAILURE, decision.status());
        assertFalse(decision.returnsInput());
        assertTrue(decision.outputs().isEmpty());
    }

    @Test
    void successWinsBeforeFailureProbabilityAndClearsHistory() {
        RecipeRule rule = rule(curve(1.0, List.of(0.0)), curve(1.0, List.of(0.0)), 0);
        ItemStack input = Items.IRON_INGOT.getDefaultInstance();
        ProcessData.withFailure(input, recipeId);
        ProcessingDecision decision = override.evaluate(recipeId, rule, outputs, input, new Random(2));
        assertEquals(ProcessingDecision.Status.SUCCESS, decision.status());
        assertEquals(Items.COPPER_INGOT, decision.outputs().get(0).getItem());
        assertEquals(0, ProcessData.readAttempts(decision.input(), recipeId));
    }

    @Test
    void maxNForcesConditionalFailureOnlyAfterSuccessCheck() {
        RecipeRule rule = rule(curve(0.0, List.of(0.0)), curve(0.0, List.of(0.0)), 1);
        ProcessingDecision decision = override.evaluate(recipeId, rule, outputs,
                Items.IRON_INGOT.getDefaultInstance(), new Random(3));
        assertEquals(ProcessingDecision.Status.FAILURE, decision.status());
        assertTrue(decision.outputs().isEmpty());
    }

    private static RecipeRule rule(ProbabilityCurve success, ProbabilityCurve failure, int maxN) {
        return new RecipeRule(true, success, failure, maxN);
    }

    private static ProbabilityCurve curve(double initial, List<Double> changes) {
        return new ProbabilityCurve(initial, changes, "");
    }

    private static ProbabilityCurve curve(double initial, String formula) {
        return new ProbabilityCurve(initial, List.of(), formula);
    }
}
