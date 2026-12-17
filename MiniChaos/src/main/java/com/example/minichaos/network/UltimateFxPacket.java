package com.example.minichaos.network;

import com.example.minichaos.client.CinematicVfx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

public record UltimateFxPacket(int entityId, int stage, double x, double y, double z,
                               float yaw, int elapsedTicks) {
    public static void encode(UltimateFxPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeVarInt(msg.stage);
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
        buf.writeFloat(msg.yaw);
        buf.writeVarInt(msg.elapsedTicks);
    }

    public static UltimateFxPacket decode(FriendlyByteBuf buf) {
        return new UltimateFxPacket(buf.readVarInt(), buf.readVarInt(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readVarInt());
    }

    public static void handle(UltimateFxPacket msg, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> CinematicVfx.start(msg.entityId(), msg.stage(),
                msg.x(), msg.y(), msg.z(), msg.yaw(), msg.elapsedTicks()));
        ctx.setPacketHandled(true);
    }
}
