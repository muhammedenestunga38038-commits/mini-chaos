package com.example.minichaos.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

/** A server-confirmed weapon impact, rendered as a short world-space gold shock bloom. */
public record GateImpactFxPacket(double x, double y, double z, int weaponType) {
    public static void encode(GateImpactFxPacket packet, FriendlyByteBuf buffer) {
        buffer.writeDouble(packet.x()); buffer.writeDouble(packet.y()); buffer.writeDouble(packet.z());
        buffer.writeVarInt(packet.weaponType());
    }
    public static GateImpactFxPacket decode(FriendlyByteBuf buffer) {
        return new GateImpactFxPacket(buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readVarInt());
    }
    public static void handle(GateImpactFxPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.example.minichaos.client.GateOfBabylonVfx.addImpact(
                        packet.x(), packet.y(), packet.z(), packet.weaponType())));
        context.setPacketHandled(true);
    }
}
