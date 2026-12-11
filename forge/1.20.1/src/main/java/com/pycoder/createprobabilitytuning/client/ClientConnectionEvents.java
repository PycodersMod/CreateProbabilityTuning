package com.pycoder.createprobabilitytuning.client;

import com.pycoder.createprobabilitytuning.network.ClientRuleSync;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid = com.pycoder.createprobabilitytuning.CreateProbabilityTuning.MOD_ID, value = Dist.CLIENT)
public final class ClientConnectionEvents {
    private ClientConnectionEvents() {
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientRuleSync.clear();
        ClientWarningHandler.reset();
    }
}
