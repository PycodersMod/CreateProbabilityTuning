package com.pycoder.createprobabilitytuning.config;

public record RecipeRule(boolean enabled, ProbabilityCurve successProbability,
                         ProbabilityCurve failureProbability, int maxN) {
    public RecipeRule {
        if (successProbability == null || failureProbability == null) {
            throw new IllegalArgumentException("Both success_probability and failure_probability are required");
        }
        if (maxN < 0) {
            throw new IllegalArgumentException("maxN must be non-negative");
        }
    }
}
