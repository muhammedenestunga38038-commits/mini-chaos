package com.example.minichaos.network;

import com.example.minichaos.client.MeteorVfx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Replicates directional meteor trajectories and impact timing; damage stays server-authoritative. */
public record MeteorVfxPacket(int ownerId, int index, int action,
                              double x, double y, double z,
                              double launchX, double launchY, double launchZ,
                              int delayTicks) {
    public static void encode(MeteorVfxPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.ownerId());
        buf.writeVarInt(msg.index());
        buf.writeByte(msg.action());
        buf.writeDouble(msg.x());
        buf.writeDouble(msg.y());
        buf.writeDouble(msg.z());
        buf.writeDouble(msg.launchX());
        buf.writeDouble(msg.launchY());
        buf.writeDouble(msg.launchZ());
        buf.writeVarInt(msg.delayTicks());
    }
    public static MeteorVfxPacket decode(FriendlyByteBuf buf) {
        return new MeteorVfxPacket(buf.readVarInt(), buf.readVarInt(), buf.readByte(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt());
    }
    public static void handle(MeteorVfxPacket msg, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            if (msg.action() == 0) {
                MeteorVfx.start(msg.ownerId(), msg.index(), msg.x(), msg.y(), msg.z(),
                        msg.launchX(), msg.launchY(), msg.launchZ(), msg.delayTicks());
            } else if (msg.action() == 1) {
                MeteorVfx.impact(msg.ownerId(), msg.index(), msg.x(), msg.y(), msg.z());
            } else if (msg.action() == 2) {
                MeteorVfx.clearOwner(msg.ownerId());
            }
        }));
        ctx.setPacketHandled(true);
    }
}
