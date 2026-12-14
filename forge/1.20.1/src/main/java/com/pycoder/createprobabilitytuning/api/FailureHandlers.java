package com.pycoder.createprobabilitytuning.api;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Public registration and dispatch API shared by CPT and addon mods. */
public final class FailureHandlers {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<String, FailureHandler> HANDLERS = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, String> RECIPE_BINDINGS = new ConcurrentHashMap<>();
    private static final java.util.Set<String> WARNED = ConcurrentHashMap.newKeySet();

    static {
        HANDLERS.put("cpt:consume", context -> FailureResult.consume());
        HANDLERS.put("cpt:retain_input", context -> FailureResult.retain(context.input()));
    }

    private FailureHandlers() {}

    public static void register(String id, FailureHandler handler) {
        ResourceLocation parsed = ResourceLocation.tryParse(id);
        if (parsed == null || handler == null) throw new IllegalArgumentException("Valid namespaced handler ID and handler are required");
        FailureHandler previous = HANDLERS.putIfAbsent(parsed.toString(), handler);
        if (previous != null && previous != handler) throw new IllegalStateException("Failure handler already registered: " + parsed);
    }

    /** Bind an addon-owned JSON entry to a handler without copying that entry into CPT's recipe JSON. */
    public static void bindRecipe(ResourceLocation recipeId, String handlerId) {
        if (recipeId == null || ResourceLocation.tryParse(handlerId) == null)
            throw new IllegalArgumentException("Valid recipe and handler IDs are required");
        String previous = RECIPE_BINDINGS.putIfAbsent(recipeId, ResourceLocation.parse(handlerId).toString());
        if (previous != null && !previous.equals(ResourceLocation.parse(handlerId).toString()))
            throw new IllegalStateException("A failure handler is already bound to " + recipeId);
    }

    public static boolean isRegistered(String id) {
        return id != null && HANDLERS.containsKey(id);
    }

    public static boolean isRegisteredForRecipe(ResourceLocation recipeId, String configuredHandler) {
        String id = configuredHandler == null || configuredHandler.isBlank()
                ? RECIPE_BINDINGS.get(recipeId) : configuredHandler;
        return id == null || HANDLERS.containsKey(id);
    }

    public static Optional<FailureResult> dispatch(ResourceLocation recipeId, String configuredHandler,
                                                   FailureContext context) {
        String id = configuredHandler == null || configuredHandler.isBlank()
                ? RECIPE_BINDINGS.get(recipeId) : configuredHandler;
        if (id == null) return Optional.empty();
        FailureHandler handler = HANDLERS.get(id);
        if (handler == null) {
            if (WARNED.add(id)) LOGGER.error("Failure handler '{}' was requested for recipe '{}' but is not registered; using CPT's default consume behavior", id, recipeId);
            return Optional.empty();
        }
        try {
            FailureResult result = handler.handle(context);
            if (result == null) {
                LOGGER.error("Failure handler '{}' returned null for recipe '{}'; using CPT's default consume behavior", id, recipeId);
                return Optional.empty();
            }
            return Optional.of(result);
        } catch (RuntimeException exception) {
            LOGGER.error("Failure handler '{}' threw while handling recipe '{}'; using CPT's default consume behavior", id, recipeId, exception);
            return Optional.empty();
        }
    }
}
