package com.example.minichaos.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record PhoenixFxPacket(int entityId, double sx, double sy, double sz, double ex, double ey, double ez,
                              float yaw, int elapsed, int activation, boolean stop) {
    public static void encode(PhoenixFxPacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.entityId);
        b.writeDouble(m.sx);
        b.writeDouble(m.sy);
        b.writeDouble(m.sz);
        b.writeDouble(m.ex);
        b.writeDouble(m.ey);
        b.writeDouble(m.ez);
        b.writeFloat(m.yaw);
        b.writeVarInt(m.elapsed);
        b.writeVarInt(m.activation);
        b.writeBoolean(m.stop);
    }

    public static PhoenixFxPacket decode(FriendlyByteBuf b) {
        return new PhoenixFxPacket(b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(),
                b.readDouble(), b.readDouble(), b.readFloat(), b.readVarInt(), b.readVarInt(), b.readBoolean());
    }

    public static void handle(PhoenixFxPacket m, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            if (com.example.minichaos.client.ActivationGuard.accept("phoenix", m.entityId(), m.activation(), m.stop())) {
                com.example.minichaos.client.PhoenixVfx.update(m);
            }
        }));
        ctx.setPacketHandled(true);
    }
}
