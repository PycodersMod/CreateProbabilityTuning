package com.pycoder.createprobabilitytuning.config;

import java.util.List;

public record RecipeRule(boolean enabled, ProbabilityCurve successProbability, ProbabilityCurve failureProbability,
                         int maxN, String failureHandler) {
    public RecipeRule(boolean enabled, ProbabilityCurve successProbability, ProbabilityCurve failureProbability, int maxN) {
        this(enabled, successProbability, failureProbability, maxN, null);
    }
    /** Internal compatibility constructor for existing GameTests; JSON no longer has a mode field. */
    @Deprecated
    public RecipeRule(boolean enabled, double initial, LegacyMode mode, List<Double> changes, String formula) {
        this(enabled, initial, mode, changes, formula, 0);
    }
    @Deprecated
    public RecipeRule(boolean enabled, double initial, LegacyMode mode, List<Double> changes, String formula, int maxN) {
        this(enabled,
                mode == LegacyMode.DISCRETE
                        ? new ProbabilityCurve(initial, changes, "")
                        : new ProbabilityCurve(initial, List.of(), formula),
                new ProbabilityCurve(0.0, List.of(0.0), ""), maxN, null);
    }
    @Deprecated public enum LegacyMode { DISCRETE, CONTINUOUS }
    public RecipeRule {
        if (successProbability == null || failureProbability == null) throw new IllegalArgumentException("Both probability curves are required");
        if (maxN < 0) throw new IllegalArgumentException("maxN must be non-negative");
        if (failureHandler != null && failureHandler.isBlank()) failureHandler = null;
    }
}
