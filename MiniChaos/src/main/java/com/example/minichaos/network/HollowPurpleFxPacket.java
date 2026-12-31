package com.example.minichaos.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

/** Replicates the server-authoritative Hollow Purple visual state to nearby clients. */
public record HollowPurpleFxPacket(int entityId, int stage, double x, double y, double z,
                                   float yaw, float pitch, int elapsedTicks,
                                   double projectileDistance, boolean projectileStopped, int impactAge,
                                   int activation) {
    public static void encode(HollowPurpleFxPacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.entityId); b.writeVarInt(m.stage); b.writeDouble(m.x); b.writeDouble(m.y); b.writeDouble(m.z);
        b.writeFloat(m.yaw); b.writeFloat(m.pitch); b.writeVarInt(m.elapsedTicks);
        b.writeDouble(m.projectileDistance); b.writeBoolean(m.projectileStopped); b.writeVarInt(m.impactAge + 1); b.writeVarInt(m.activation);
    }
    public static HollowPurpleFxPacket decode(FriendlyByteBuf b) {
        return new HollowPurpleFxPacket(b.readVarInt(), b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble(),
                b.readFloat(), b.readFloat(), b.readVarInt(), b.readDouble(), b.readBoolean(), b.readVarInt() - 1,
                b.readVarInt());
    }
    public static void handle(HollowPurpleFxPacket m, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            if (com.example.minichaos.client.ActivationGuard.accept("hollow", m.entityId(), m.activation(), m.stage() < 0)) {
                com.example.minichaos.client.HollowPurpleVfx.update(m.entityId(), m.stage(), m.x(), m.y(), m.z(),
                        m.yaw(), m.pitch(), m.elapsedTicks(), m.projectileDistance(), m.projectileStopped(), m.impactAge());
            }
        }));
        ctx.setPacketHandled(true);
    }
}
