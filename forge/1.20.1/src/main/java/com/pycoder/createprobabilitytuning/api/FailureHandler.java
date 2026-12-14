package com.pycoder.createprobabilitytuning.api;

@FunctionalInterface
public interface FailureHandler {
    FailureResult handle(FailureContext context);
}
