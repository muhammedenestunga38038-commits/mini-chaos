package com.example.minichaos.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record TengaiFxPacket(int entityId, double x, double y, double z, float yaw, int elapsed, int activation,
                             boolean stop) {
    public static void encode(TengaiFxPacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.entityId);
        b.writeDouble(m.x);
        b.writeDouble(m.y);
        b.writeDouble(m.z);
        b.writeFloat(m.yaw);
        b.writeVarInt(m.elapsed);
        b.writeVarInt(m.activation);
        b.writeBoolean(m.stop);
    }

    public static TengaiFxPacket decode(FriendlyByteBuf b) {
        return new TengaiFxPacket(b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(),
                b.readVarInt(), b.readVarInt(), b.readBoolean());
    }

    public static void handle(TengaiFxPacket m, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            if (com.example.minichaos.client.ActivationGuard.accept("tengai", m.entityId(), m.activation(), m.stop())) {
                com.example.minichaos.client.TengaiVfx.update(m.entityId(), m.x(), m.y(), m.z(), m.yaw(),
                        m.elapsed(), m.stop());
            }
        }));
        ctx.setPacketHandled(true);
    }
}
