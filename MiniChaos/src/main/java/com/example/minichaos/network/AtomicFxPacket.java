package com.example.minichaos.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

/** Replicates only visual timeline state; all gameplay remains server-authoritative. */
public record AtomicFxPacket(int entityId, int stage, double x, double y, double z,
                             float yaw, int elapsedTicks) {
    public static void encode(AtomicFxPacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.entityId); b.writeVarInt(m.stage);
        b.writeDouble(m.x); b.writeDouble(m.y); b.writeDouble(m.z);
        b.writeFloat(m.yaw); b.writeVarInt(m.elapsedTicks);
    }
    public static AtomicFxPacket decode(FriendlyByteBuf b) {
        return new AtomicFxPacket(b.readVarInt(), b.readVarInt(), b.readDouble(), b.readDouble(),
                b.readDouble(), b.readFloat(), b.readVarInt());
    }
    public static void handle(AtomicFxPacket m, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.example.minichaos.client.AtomicVfx.update(
                        m.entityId(), m.stage(), m.x(), m.y(), m.z(), m.yaw(), m.elapsedTicks())));
        ctx.setPacketHandled(true);
    }
}
