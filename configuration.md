# Create Probability Tuning Configuration Guide

This guide describes `config/create_probability_tuning.json` for the Forge 1.20.1 project. JSON comments are not valid and will make the file fail to parse; use this guide instead of inserting comments into the active JSON file.

## File structure

```json
{
  "recipes": {
    "create:precision_mechanism": {
      "enabled": true,
      "success_probability": [0.05, "0.01 * n"],
      "failure_probability": [0.10, "0.005 * n"],
      "max_n": 0,
      "failure_handler": "cpt:consume"
    }
  }
}
```

`recipes` maps full Minecraft recipe IDs to CPT rules. A recipe ID has the form `namespace:path` and must match a recipe loaded by the game. Rules for unknown IDs do not affect recipes.

## Rule fields

| Field | Type | Meaning |
|---|---|---|
| `enabled` | Boolean | Enables this rule. Defaults to `true` when omitted. |
| `success_probability` | Two-item array | Initial success probability and its per-miss increment source. Required. |
| `failure_probability` | Two-item array | Initial conditional failure probability and its per-miss increment source. Required. |
| `max_n` | Non-negative integer | `0` disables the forced-failure limit. A positive value forces failure only when that numbered attempt has missed its success roll. Defaults to `0`. |
| `failure_handler` | Namespaced string | Optional registered failure handler. Omit it to keep the existing default: consume the input. Built-ins are `cpt:consume` and `cpt:retain_input`; addons may register additional handlers. |

The first value in each probability tuple must be a finite number from `0` to `1`. It is the probability before any retained misses.

## Select a change mode

The JSON type of the second tuple value selects the mode automatically. Do not add a `mode` field.

### Continuous expression

```json
"success_probability": [0.05, "0.01 * n"]
```

The quoted expression is evaluated using `n`, the number of retained misses before the current attempt. It must be accepted by CPT's expression validator. Common arithmetic operators and parentheses are supported; see the example file and diagnostics for invalid expressions. For this example, the base probability is 5%, then the curve adds 1 percentage point per recorded miss, subject to the legal probability range.

### Discrete increments

```json
"success_probability": [0.10, [0.02, 0.03, 0.05]]
```

The first retained miss adds `0.02`, the second adds `0.03`, and the third and later misses add `0.05`. The last increment repeats after the list ends. The list must be non-empty and contain only finite numbers.

Use either a string expression or an array of numbers for each curve, never both. Success and failure curves have independent initial values and increments but share the same miss count.

## Success, failure, and retained miss

The success roll is performed first. On success, the configured recipe's output pool and output weights determine the result. Only when success misses is the conditional failure roll evaluated. A failure consumes the processing input; a retained miss preserves the input and advances its recorded miss count. Therefore, `failure_probability` is not the overall chance of failure; it is the chance of failure given that the success roll missed.

`max_n` does not skip the success roll. If the attempt number reaches `max_n` and success still misses, the outcome is forced to failure rather than retaining the input again.

## Failure handlers and addon API

Only the conditional **failure** outcome calls `failure_handler`. Successful outputs, retained misses, and the probability calculations are unchanged. A handler can consume the input, return the original input, or return a replacement stack. If the ID is not registered, or the handler throws/returns `null`, CPT logs a diagnostic and uses the original consume-input behavior.

An addon registers a handler during common setup:

```java
FailureHandlers.register("cr:failure", context -> {
    if (context.level() instanceof ServerLevel level && context.position() != null) {
        level.sendParticles(ParticleTypes.SMOKE,
                context.position().getX() + 0.5, context.position().getY() + 0.5,
                context.position().getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.01);
    }
    return FailureResult.retain(context.input());
});
```

The CPT rule can select it with `"failure_handler": "cr:failure"`. The `FailureContext` provides `recipeId()`, a defensive copy from `input()`, the current `attempt()` (retained misses plus this attempt), `machineType()`, `level()`, and `position()`; world and position can be `null` when called through a generic Create path that has no block entity context.

An addon may keep recipe-to-handler choices in its own JSON and bind them without duplicating those choices in CPT's JSON:

```java
FailureHandlers.register("cr:failure", context -> FailureResult.consume());
FailureHandlers.bindRecipe(new ResourceLocation("create", "cutting/andesite_alloy"), "cr:failure");
```

For addon-owned processing that does not pass through CPT's configured recipe rules, the addon can call `FailureHandlers.dispatch(recipeId, handlerId, context)` when its own probability logic selects failure. Use `orElseGet(FailureResult::consume)` for the same safe default. `FailureResult.consume()`, `FailureResult.retain(stack)`, and `FailureResult.replace(stack)` express the three supported outcomes.

## More examples

When `config/create_probability_tuning.json` does not exist, CPT copies the bundled default rules into it. The defaults demonstrate rules on four vanilla Create recipes: pressing, crushing, milling, and sequenced assembly. Across these rules, both success and failure curves show continuous expressions and discrete increment lists; `max_n` demonstrates both a positive cap and `0` (no forced-failure cap). Edit or remove these entries to suit your pack. Existing config files are preserved and are not overwritten on startup. The Forge and NeoForge default files are kept in sync.

The example file at `forge/1.20.1/src/main/resources/examples/create_probability_tuning.example.json` contains a compact subset of the same supported syntax.

## Runtime notes

- The server loads and validates the configuration and synchronizes active rules to connected clients.
- Changes can be reloaded with the mod's supported config reload command/event path; check the in-game command suggestions for the exact command in the current version.
- Invalid entries are reported in logs and the client warning screen. Fix the reported recipe ID or field and reload.
- Keep a backup when editing a production server configuration. Test probability changes in a disposable world before applying them to an established pack.
