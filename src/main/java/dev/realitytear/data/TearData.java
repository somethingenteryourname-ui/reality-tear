package dev.realitytear.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.realitytear.RealityTear;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * A player's progress through the story. Saved with the player and kept through death.
 *
 * @param playTicks  ticks played in the Overworld (the tear only shows up after a while)
 * @param stage      0 = nothing yet, 1 = saw the tear, 2 = reopened it, 3 = reached the Fracture, 4 = escaped
 * @param insights   which visions the player has had (see {@code Story})
 * @param hasScar    whether {@code scar} is set
 * @param scar       where the tear closed (the Reality Scar)
 * @param hasReturn  whether {@code returnPos} is set
 * @param returnPos  where to come back to in the Overworld when leaving the Fracture
 */
public record TearData(int playTicks, int stage, List<String> insights, boolean hasScar, long scar,
                       boolean hasReturn, long returnPos) {

    public static final TearData EMPTY = new TearData(0, 0, List.of(), false, 0L, false, 0L);

    public static final Codec<TearData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("play_ticks", 0).forGetter(TearData::playTicks),
            Codec.INT.optionalFieldOf("stage", 0).forGetter(TearData::stage),
            Codec.STRING.listOf().optionalFieldOf("insights", List.of()).forGetter(TearData::insights),
            Codec.BOOL.optionalFieldOf("has_scar", false).forGetter(TearData::hasScar),
            Codec.LONG.optionalFieldOf("scar", 0L).forGetter(TearData::scar),
            Codec.BOOL.optionalFieldOf("has_return", false).forGetter(TearData::hasReturn),
            Codec.LONG.optionalFieldOf("return_pos", 0L).forGetter(TearData::returnPos)
    ).apply(i, TearData::new));

    public static AttachmentType<TearData> TYPE;

    public static void init() {
        TYPE = AttachmentRegistry.<TearData>create(RealityTear.id("story"),
                builder -> builder.persistent(CODEC).copyOnDeath().initializer(() -> EMPTY));
    }

    public static TearData get(ServerPlayerEntity player) {
        TearData data = player.getAttached(TYPE);
        return data == null ? EMPTY : data;
    }

    public static void set(ServerPlayerEntity player, TearData data) {
        player.setAttached(TYPE, data);
    }

    public static void update(ServerPlayerEntity player, java.util.function.UnaryOperator<TearData> f) {
        set(player, f.apply(get(player)));
    }

    public boolean knows(String insight) {
        return insights.contains(insight);
    }

    public BlockPos scarPos() {
        return hasScar ? BlockPos.fromLong(scar) : null;
    }

    public BlockPos returnBlockPos() {
        return hasReturn ? BlockPos.fromLong(returnPos) : null;
    }

    public TearData withPlayTicks(int t) {
        return new TearData(t, stage, insights, hasScar, scar, hasReturn, returnPos);
    }

    /** Stages only ever go up. */
    public TearData atLeast(int s) {
        return new TearData(playTicks, Math.max(stage, s), insights, hasScar, scar, hasReturn, returnPos);
    }

    public TearData withStage(int s) {
        return new TearData(playTicks, s, insights, hasScar, scar, hasReturn, returnPos);
    }

    public TearData withInsight(String insight) {
        if (insights.contains(insight)) return this;
        List<String> copy = new ArrayList<>(insights);
        copy.add(insight);
        return new TearData(playTicks, stage, copy, hasScar, scar, hasReturn, returnPos);
    }

    public TearData withScar(BlockPos pos) {
        return new TearData(playTicks, stage, insights, true, pos.asLong(), hasReturn, returnPos);
    }

    public TearData withReturn(BlockPos pos) {
        return new TearData(playTicks, stage, insights, hasScar, scar, true, pos.asLong());
    }

    public TearData reset() {
        return EMPTY;
    }
}
