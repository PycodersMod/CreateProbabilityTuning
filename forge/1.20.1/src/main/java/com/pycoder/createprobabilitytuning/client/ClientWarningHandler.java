package com.pycoder.createprobabilitytuning.client;

import com.pycoder.createprobabilitytuning.config.ConfigDiagnostic;
import com.pycoder.createprobabilitytuning.config.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.util.List;

@EventBusSubscriber(modid = com.pycoder.createprobabilitytuning.CreateProbabilityTuning.MOD_ID, value = Dist.CLIENT)
public final class ClientWarningHandler {
    private static final WarningQueue WARNINGS = new WarningQueue();
    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean loaded;
    private static int ticksSinceLoad;

    private ClientWarningHandler() {
    }

    public static void enqueue(List<ConfigDiagnostic> diagnostics) {
        for (ConfigDiagnostic diagnostic : diagnostics.stream()
                .filter(ClientWarningHandler::shouldDisplay)
                .toList()) {
            WARNINGS.enqueue(List.of(diagnostic));
        }
    }

    public static void reset() {
        loaded = false;
        ticksSinceLoad = 0;
        WARNINGS.clear();
    }

    private static boolean shouldDisplay(ConfigDiagnostic diagnostic) {
        return diagnostic.type() == ConfigDiagnostic.Type.NUMERIC_RISK;
    }

    public static void showNext() {
        Minecraft minecraft = Minecraft.getInstance();
        ConfigDiagnostic diagnostic = WARNINGS.poll();
        if (diagnostic != null) {
            LOGGER.info("Displaying configuration warning screen for {}", diagnostic.recipeId());
            minecraft.setScreen(new WarningScreen(diagnostic, ClientWarningHandler::showNext, minecraft.screen));
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (loaded) {
            if (++ticksSinceLoad == 20) {
                showNext();
            }
            return;
        }
        // 客户端最初几个 tick 可能发生在配方/资源重载完成之前。
        // 等初次重载完成后再显示界面。
        loaded = true;
        var configPath = FMLPaths.CONFIGDIR.get().resolve("create_probability_tuning.json");
        enqueue(new ConfigManager().load(configPath).diagnostics());
    }

}
