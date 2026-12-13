package com.pycoder.createprobabilitytuning.network;

import com.pycoder.createprobabilitytuning.config.ModConfig;
import com.pycoder.createprobabilitytuning.config.RecipeRule;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

public final class RuleSyncNetwork {
    private static final AtomicLong REVISION = new AtomicLong();
    private static volatile ModConfig current = new ModConfig(Map.of(), List.of());
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("createprobabilitytuning", "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private RuleSyncNetwork() {
    }

    public static void register() {
        CHANNEL.messageBuilder(RuleSyncPayload.class, 0)
                .encoder(RuleSyncPayload::encode)
                .decoder(RuleSyncPayload::decode)
                .consumerMainThread((payload, context) -> ClientRuleSync.accept(payload))
                .add();
    }

    public static void replace(ModConfig config) {
        current = config;
        REVISION.incrementAndGet();
    }

    public static void sendTo(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), snapshot());
    }

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sendTo(player);
    }

    private static RuleSyncPayload snapshot() {
        List<RuleSyncPayload.Entry> entries = new ArrayList<>();
        current.recipes().forEach((id, rule) -> entries.add(new RuleSyncPayload.Entry(id, rule)));
        return new RuleSyncPayload(REVISION.get(), entries);
    }
}
