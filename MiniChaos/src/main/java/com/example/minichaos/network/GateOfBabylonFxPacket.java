package com.example.minichaos.network;

import com.example.minichaos.client.GateOfBabylonVfx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

/** Synchronizes the golden-gate cinematic timeline; hit resolution remains server-authoritative. */
public record GateOfBabylonFxPacket(int entityId, double x, double y, double z, float yaw, float pitch, int elapsed, boolean stop) {
    public static void encode(GateOfBabylonFxPacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.entityId); b.writeDouble(m.x); b.writeDouble(m.y); b.writeDouble(m.z);
        b.writeFloat(m.yaw); b.writeFloat(m.pitch); b.writeVarInt(m.elapsed); b.writeBoolean(m.stop);
    }
    public static GateOfBabylonFxPacket decode(FriendlyByteBuf b) {
        return new GateOfBabylonFxPacket(b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble(),
                b.readFloat(), b.readFloat(), b.readVarInt(), b.readBoolean());
    }
    public static void handle(GateOfBabylonFxPacket m, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                GateOfBabylonVfx.update(m.entityId(), m.x(), m.y(), m.z(), m.yaw(), m.pitch(), m.elapsed(), m.stop())));
        ctx.setPacketHandled(true);
    }
}
