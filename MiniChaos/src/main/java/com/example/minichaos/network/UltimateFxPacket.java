package com.example.minichaos.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client visual-state packet. The client-only class is resolved only on physical clients. */
public record UltimateFxPacket(int entityId, int stage, double x, double y, double z,
                               double groundY, float yaw, int elapsedTicks) {
    public static void encode(UltimateFxPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeVarInt(msg.stage);
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
        buf.writeDouble(msg.groundY);
        buf.writeFloat(msg.yaw);
        buf.writeVarInt(msg.elapsedTicks);
    }

    public static UltimateFxPacket decode(FriendlyByteBuf buf) {
        return new UltimateFxPacket(buf.readVarInt(), buf.readVarInt(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readVarInt());
    }

    public static void handle(UltimateFxPacket msg, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.example.minichaos.client.CinematicVfx.start(
                        msg.entityId(), msg.stage(), msg.x(), msg.y(), msg.z(), msg.groundY(),
                        msg.yaw(), msg.elapsedTicks())));
        ctx.setPacketHandled(true);
    }
}
