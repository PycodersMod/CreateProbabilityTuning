package com.pycoder.createprobabilitytuning.config;

import com.pycoder.createprobabilitytuning.probability.ContinuousCalculator;
import com.pycoder.createprobabilitytuning.probability.DiscreteCalculator;

import java.util.List;

/** A probability's initial value and per-miss increments. The source form determines its mode. */
public record ProbabilityCurve(double initial, List<Double> changes, String formula) {
    public ProbabilityCurve {
        changes = changes == null ? List.of() : List.copyOf(changes);
        formula = formula == null ? "" : formula;
        if (!Double.isFinite(initial) || initial < 0.0 || initial > 1.0) {
            throw new IllegalArgumentException("Initial probability must be finite and in [0,1]");
        }
        if (changes.isEmpty() == formula.isBlank()) {
            throw new IllegalArgumentException("Exactly one of changes or formula must be provided");
        }
    }

    public double calculate(int misses) {
        return changes.isEmpty()
                ? new ContinuousCalculator(formula).calculate(initial, misses)
                : new DiscreteCalculator(changes).calculate(initial, misses);
    }

    public boolean isContinuous() {
        return !formula.isBlank();
    }
}
