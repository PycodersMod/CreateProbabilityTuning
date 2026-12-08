package com.pycoder.createprobabilitytuning.network;

import com.pycoder.createprobabilitytuning.CreateProbabilityTuning;
import com.pycoder.createprobabilitytuning.config.RecipeRule;
import com.pycoder.createprobabilitytuning.config.ProbabilityCurve;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public record RuleSyncPayload(long revision, List<Entry> entries) implements CustomPacketPayload {
    public static final Type<RuleSyncPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(CreateProbabilityTuning.MOD_ID, "rule_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RuleSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public RuleSyncPayload decode(RegistryFriendlyByteBuf buffer) {
            long revision = buffer.readLong();
            int count = buffer.readVarInt();
            if (count < 0 || count > 4096) {
                throw new IllegalArgumentException("Invalid probability rule count: " + count);
            }
            List<Entry> entries = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                String id = buffer.readUtf(256);
                boolean enabled = buffer.readBoolean();
                ProbabilityCurve success = readCurve(buffer);
                ProbabilityCurve failure = readCurve(buffer);
                int maxN = buffer.readVarInt();
                if (maxN < 0) throw new IllegalArgumentException("Invalid max_n");
                entries.add(new Entry(id, new RecipeRule(enabled, success, failure, maxN)));
            }
            return new RuleSyncPayload(revision, entries);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buffer, RuleSyncPayload payload) {
            if (payload.entries.size() > 4096) throw new IllegalArgumentException("Too many probability rules");
            buffer.writeLong(payload.revision);
            buffer.writeVarInt(payload.entries.size());
            for (Entry entry : payload.entries) {
                buffer.writeUtf(entry.recipeId, 256);
                RecipeRule rule = entry.rule;
                buffer.writeBoolean(rule.enabled());
                writeCurve(buffer, rule.successProbability());
                writeCurve(buffer, rule.failureProbability());
                buffer.writeVarInt(rule.maxN());
            }
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public record Entry(String recipeId, RecipeRule rule) {
    }

    private static ProbabilityCurve readCurve(RegistryFriendlyByteBuf buffer) {
        double initial = buffer.readDouble();
        boolean continuous = buffer.readBoolean();
        if (continuous) return new ProbabilityCurve(initial, List.of(), buffer.readUtf(1024));
        int count = buffer.readVarInt();
        if (count < 1 || count > 256) throw new IllegalArgumentException("Invalid change count");
        List<Double> values = new ArrayList<>(count);
        for (int i = 0; i < count; i++) values.add(buffer.readDouble());
        return new ProbabilityCurve(initial, values, "");
    }

    private static void writeCurve(RegistryFriendlyByteBuf buffer, ProbabilityCurve curve) {
        buffer.writeDouble(curve.initial());
        buffer.writeBoolean(curve.isContinuous());
        if (curve.isContinuous()) {
            buffer.writeUtf(curve.formula(), 1024);
        } else {
            buffer.writeVarInt(curve.changes().size());
            curve.changes().forEach(buffer::writeDouble);
        }
    }
}
