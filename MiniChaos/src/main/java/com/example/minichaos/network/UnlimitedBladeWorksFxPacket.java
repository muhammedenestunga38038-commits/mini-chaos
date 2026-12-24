package com.example.minichaos.network;

import com.example.minichaos.client.UnlimitedBladeWorksVfx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Replicates the Reality Marble timeline to nearby clients; it carries no combat state. */
public record UnlimitedBladeWorksFxPacket(int entityId, double x, double y, double z,
                                          float yaw, float pitch, int elapsed, boolean stop,
                                          int activation) {
    public static void encode(UnlimitedBladeWorksFxPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.entityId);
        buffer.writeDouble(packet.x);
        buffer.writeDouble(packet.y);
        buffer.writeDouble(packet.z);
        buffer.writeFloat(packet.yaw);
        buffer.writeFloat(packet.pitch);
        buffer.writeVarInt(packet.elapsed);
        buffer.writeBoolean(packet.stop);
        buffer.writeVarInt(packet.activation);
    }

    public static UnlimitedBladeWorksFxPacket decode(FriendlyByteBuf buffer) {
        return new UnlimitedBladeWorksFxPacket(buffer.readVarInt(), buffer.readDouble(), buffer.readDouble(),
                buffer.readDouble(), buffer.readFloat(), buffer.readFloat(), buffer.readVarInt(), buffer.readBoolean(),
                buffer.readVarInt());
    }

    public static void handle(UnlimitedBladeWorksFxPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            if (com.example.minichaos.client.ActivationGuard.accept("blades", packet.entityId(),
                    packet.activation(), packet.stop())) {
                UnlimitedBladeWorksVfx.update(packet.entityId(), packet.x(), packet.y(), packet.z(),
                        packet.yaw(), packet.pitch(), packet.elapsed(), packet.stop());
            }
        }));
        context.setPacketHandled(true);
    }
}
