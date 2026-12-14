package com.pycoder.createprobabilitytuning.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigRuntimeTest {
    @Test
    void reloadCreatesAndLoadsTheConfiguredFile() throws Exception {
        Path config = Files.createTempDirectory("cpt-runtime").resolve("create_probability_tuning.json");
        ConfigRuntime runtime = new ConfigRuntime(config, new ConfigManager());

        ModConfig result = runtime.reload();

        assertTrue(Files.exists(config));
        assertEquals(4, result.recipes().size());
        assertTrue(result.recipes().containsKey("create:pressing/iron_ingot"));
        assertTrue(result.recipes().containsKey("create:crushing/raw_iron"));
        assertTrue(result.recipes().containsKey("create:milling/wheat"));
        assertTrue(result.recipes().containsKey("create:sequenced_assembly/precision_mechanism"));
        assertTrue(result.diagnostics().isEmpty());
        assertTrue(runtime.current() == result);
    }
}
