package dev.realitytear.net;

import dev.realitytear.RealityTear;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** A full-screen effect on the client: see {@link Net} for the kinds. */
public record ScreenFxS2C(int kind, int ticks, float strength) implements CustomPayload {

    public static final CustomPayload.Id<ScreenFxS2C> ID = new CustomPayload.Id<>(RealityTear.id("screen_fx"));

    public static final PacketCodec<RegistryByteBuf, ScreenFxS2C> CODEC =
            PacketCodec.tuple(PacketCodecs.VAR_INT, ScreenFxS2C::kind, PacketCodecs.VAR_INT, ScreenFxS2C::ticks,
                    PacketCodecs.FLOAT, ScreenFxS2C::strength, ScreenFxS2C::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
