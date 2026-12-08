package com.pycoder.createprobabilitytuning.network;

import com.pycoder.createprobabilitytuning.config.ProbabilityCurve;
import com.pycoder.createprobabilitytuning.config.RecipeRule;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

public record RuleSyncPayload(long revision, List<Entry> entries) {
    public static RuleSyncPayload decode(FriendlyByteBuf buffer) {
        long revision = buffer.readLong();
        int count = buffer.readVarInt();
        if (count < 0 || count > 4096) throw new IllegalArgumentException("Invalid probability rule count: " + count);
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

    public void encode(FriendlyByteBuf buffer) {
        if (entries.size() > 4096) throw new IllegalArgumentException("Too many probability rules");
        buffer.writeLong(revision);
        buffer.writeVarInt(entries.size());
        for (Entry entry : entries) {
            buffer.writeUtf(entry.recipeId, 256);
            RecipeRule rule = entry.rule;
            buffer.writeBoolean(rule.enabled());
            writeCurve(buffer, rule.successProbability());
            writeCurve(buffer, rule.failureProbability());
            buffer.writeVarInt(rule.maxN());
        }
    }

    public record Entry(String recipeId, RecipeRule rule) { }

    private static ProbabilityCurve readCurve(FriendlyByteBuf buffer) {
        double initial = buffer.readDouble();
        boolean continuous = buffer.readBoolean();
        if (continuous) return new ProbabilityCurve(initial, List.of(), buffer.readUtf(1024));
        int count = buffer.readVarInt();
        if (count < 1 || count > 256) throw new IllegalArgumentException("Invalid change count");
        List<Double> changes = new ArrayList<>(count);
        for (int i = 0; i < count; i++) changes.add(buffer.readDouble());
        return new ProbabilityCurve(initial, changes, "");
    }

    private static void writeCurve(FriendlyByteBuf buffer, ProbabilityCurve curve) {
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
