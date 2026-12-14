package com.pycoder.createprobabilitytuning.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigManagerTest {
    private final ConfigManager manager = new ConfigManager();

    @Test
    void createsDefaultConfigWhenFileIsMissing() throws Exception {
        Path config = Files.createTempDirectory("cpt-config").resolve("create_probability_tuning.json");
        manager.ensureDefaultFile(config);
        assertTrue(Files.exists(config));
        assertTrue(Files.readString(config).contains("recipes"));

        ModConfig defaults = manager.load(config);
        assertEquals(4, defaults.recipes().size());
        assertTrue(defaults.recipes().containsKey("create:pressing/iron_ingot"));
        assertTrue(defaults.recipes().containsKey("create:crushing/raw_iron"));
        assertTrue(defaults.recipes().containsKey("create:milling/wheat"));
        assertTrue(defaults.recipes().containsKey("create:sequenced_assembly/precision_mechanism"));
        assertTrue(defaults.diagnostics().isEmpty());
        assertTrue(defaults.recipes().values().stream()
                .anyMatch(rule -> rule.successProbability().isContinuous()));
        assertTrue(defaults.recipes().values().stream()
                .anyMatch(rule -> !rule.successProbability().isContinuous()));
        assertTrue(defaults.recipes().values().stream().anyMatch(rule -> rule.maxN() > 0));
        assertTrue(defaults.recipes().values().stream().anyMatch(rule -> rule.maxN() == 0));
    }

    @Test
    void infersDiscreteAndContinuousCurvesFromTupleSecondElement() throws Exception {
        Path config = configFile("""
                {"recipes": {
                  "create:discrete": {
                    "success_probability": [0.2, [0.2, 0.1, 0.05, 0.0]],
                    "failure_probability": [0.1, [0.01, 0.02]],
                    "max_n": 7
                  },
                  "create:continuous": {
                    "success_probability": [0.2, "0.05*sin(n)"],
                    "failure_probability": [0.1, "0.01*n"]
                  }
                }}
                """);

        ModConfig result = manager.load(config);
        RecipeRule discrete = result.recipes().get("create:discrete");
        RecipeRule continuous = result.recipes().get("create:continuous");

        assertEquals(2, result.recipes().size());
        assertEquals(4, discrete.successProbability().changes().size());
        assertFalse(discrete.successProbability().isContinuous());
        assertEquals(7, discrete.maxN());
        assertEquals("0.05*sin(n)", continuous.successProbability().formula());
        assertTrue(continuous.failureProbability().isContinuous());
        assertTrue(result.diagnostics().isEmpty());
    }

    @Test
    void readsOptionalFailureHandlerAndLeavesItUnsetByDefault() throws Exception {
        Path config = configFile("""
                {"recipes": {
                  "create:custom": {"success_probability": [0.5, [0.0]], "failure_probability": [0.5, [0.0]], "failure_handler": "cr:custom_failure"},
                  "create:default": {"success_probability": [0.5, [0.0]], "failure_probability": [0.5, [0.0]]}
                }}
                """);
        ModConfig result = manager.load(config);
        assertEquals("cr:custom_failure", result.recipes().get("create:custom").failureHandler());
        assertEquals(null, result.recipes().get("create:default").failureHandler());
        assertTrue(result.diagnostics().isEmpty());
    }

    @Test
    void rejectsMalformedTuplesAndOutOfRangeInitialProbabilityPerRule() throws Exception {
        Path config = configFile("""
                {"recipes": {
                  "create:valid": {"success_probability": [0.2, [0.1]], "failure_probability": [0.0, "0.0"]},
                  "create:short": {"success_probability": [0.2], "failure_probability": [0.0, [0.0]]},
                  "create:empty": {"success_probability": [0.2, []], "failure_probability": [0.0, [0.0]]},
                  "create:range": {"success_probability": [1.1, [0.0]], "failure_probability": [0.0, [0.0]]}
                }}
                """);

        ModConfig result = manager.load(config);
        assertEquals(1, result.recipes().size());
        assertTrue(result.recipes().containsKey("create:valid"));
        assertEquals(3, result.diagnostics().size());
    }

    @Test
    void rejectsLegacyModeAndInitialChangeShape() throws Exception {
        Path config = configFile("""
                {"recipes": {
                  "create:legacy": {"initial": 0.2, "mode": "discrete", "change": [0.1]}
                }}
                """);
        ModConfig result = manager.load(config);
        assertTrue(result.recipes().isEmpty());
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.severity() == ConfigDiagnostic.Severity.ERROR));
    }

    @Test
    void validatesFormulaVariablesAndKeepsOtherRules() throws Exception {
        Path config = configFile("""
                {"recipes": {
                  "create:bad": {"success_probability": [0.2, "exp(x)"], "failure_probability": [0.1, [0.0]]},
                  "create:good": {"success_probability": [0.2, "0.01*n"], "failure_probability": [0.1, [0.0]], "max_n": 5}
                }}
                """);
        ModConfig result = manager.load(config);
        assertFalse(result.recipes().containsKey("create:bad"));
        assertTrue(result.recipes().containsKey("create:good"));
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.recipeId().equals("create:bad")
                && d.severity() == ConfigDiagnostic.Severity.ERROR));
    }

    @Test
    void rejectsNegativeOrFractionalMaxN() throws Exception {
        Path config = configFile("""
                {"recipes": {
                  "create:negative": {"success_probability": [0.2, [0.1]], "failure_probability": [0.1, [0.0]], "max_n": -1},
                  "create:fraction": {"success_probability": [0.2, [0.1]], "failure_probability": [0.1, [0.0]], "max_n": 1.5}
                }}
                """);
        ModConfig result = manager.load(config);
        assertTrue(result.recipes().isEmpty());
        assertEquals(2, result.diagnostics().size());
    }

    @Test
    void corruptJsonKeepsFileAndReturnsEmptyConfig() throws Exception {
        Path config = Files.createTempFile("cpt-config", ".json");
        String original = "{ not valid json";
        Files.writeString(config, original);
        ModConfig result = manager.load(config);
        assertTrue(result.recipes().isEmpty());
        assertFalse(result.diagnostics().isEmpty());
        assertEquals(original, Files.readString(config));
    }

    private static Path configFile(String contents) throws Exception {
        Path config = Files.createTempFile("cpt-config", ".json");
        Files.writeString(config, contents);
        return config;
    }
}
