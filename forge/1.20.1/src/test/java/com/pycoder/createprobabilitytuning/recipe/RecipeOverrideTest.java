package com.pycoder.createprobabilitytuning.recipe;

import com.pycoder.createprobabilitytuning.config.ProbabilityCurve;
import com.pycoder.createprobabilitytuning.config.RecipeRule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RecipeOverrideTest {
    private final RecipeOverride override = new RecipeOverride();

    @Test
    void discreteSuccessAndFailureCurvesUseSharedMissHistory() {
        RecipeRule rule = rule(curve(0.1, List.of(0.2, 0.3)), curve(0.05, List.of(0.1, 0.2)));
        assertEquals(0.6, override.calculateSuccessChance(rule, 2), 1.0e-12);
        assertEquals(0.35, override.calculateFailureChance(rule, 2), 1.0e-12);
    }

    @Test
    void continuousSuccessAndFailureCurvesUseSameMissCount() {
        RecipeRule rule = rule(curve(0.1, "0.05*n"), curve(0.2, "0.01*n"));
        assertEquals(0.4, override.calculateSuccessChance(rule, 3), 1.0e-12);
        assertEquals(0.26, override.calculateFailureChance(rule, 3), 1.0e-12);
    }

    private static RecipeRule rule(ProbabilityCurve success, ProbabilityCurve failure) {
        return new RecipeRule(true, success, failure, 0);
    }

    private static ProbabilityCurve curve(double initial, List<Double> changes) {
        return new ProbabilityCurve(initial, changes, "");
    }

    private static ProbabilityCurve curve(double initial, String formula) {
        return new ProbabilityCurve(initial, List.of(), formula);
    }
}
